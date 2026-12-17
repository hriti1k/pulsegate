import React, { useEffect, useState } from "react";
import { Activity, Globe, ShieldCheck, Clock, AlertTriangle } from "lucide-react";
import { AreaChart, Area, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from "recharts";
const labels={ONLINE:"Online",REDIRECT:"Redirect reachable",HTTP_ERROR:"HTTP error",UNREACHABLE:"Unreachable",TLS_ERROR:"TLS error",BLOCKED:"Blocked destination",UNSUPPORTED:"HEAD unsupported"};
const success=new Set(["ONLINE","REDIRECT"]);
const time=v=>v?new Date(v).toLocaleString():"—";
function Metric({label,value,detail,color}) {return <div className="bg-slate-950 border border-slate-800 rounded-lg p-4 min-w-0"><div className="text-xs text-slate-400">{label}</div><div className="text-xl font-semibold mt-2 break-words" style={{color:color||"var(--pg-text)"}}>{value}</div><div className="text-xs text-slate-400 mt-1">{detail}</div></div>}
export default function WebsiteHealth({project,api}) {
 const [data,setData]=useState(null),[error,setError]=useState(false);
 useEffect(()=>{let disposed=false, busy=false;setData(null);setError(false);
  async function load(){if(busy)return;busy=true;try{const res=await api.get(`/api/projects/${project.id}/website-health`,{timeout:10000});if(!disposed){setData(res.data);setError(false)}}catch{if(!disposed)setError(true)}finally{busy=false}}
  load();const timer=setInterval(load,5000);return()=>{disposed=true;clearInterval(timer)};
 },[project.id]);
 const latest=data?.latest, status=latest?.status, stale=latest&&Date.now()-new Date(latest.checkedAt).getTime()>180000;
 const points=(data?.checks||[]).slice().reverse().map(c=>({time:new Date(c.checkedAt).toLocaleTimeString([], {hour:"2-digit",minute:"2-digit",second:"2-digit"}),latency:c.httpStatus==null?null:c.latencyMs}));
 const sslDays=latest?.sslExpiresAt?Math.ceil((new Date(latest.sslExpiresAt).getTime()-Date.now())/86400000):null;
 return <section className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-5">
  <div className="flex flex-wrap items-start justify-between gap-3"><div><h2 className="text-base font-semibold flex items-center gap-2"><Globe className="w-5 h-5 text-sky-400"/> Automatic Website Monitoring</h2><p className="text-xs text-slate-400 mt-1 break-all">{project.targetUrl} · Read-only HTTPS checks, no website code changes needed</p></div><span className="text-xs text-slate-400 flex items-center gap-2"><Clock className="w-4 h-4"/> Target interval: 60 seconds</span></div>
  {error&&<div className="text-sm text-amber-400">Could not refresh health data. Retrying automatically; displayed results may be stale.</div>}
  {data?.enabled===false&&<div className="text-sm text-amber-400">Website checks are disabled on this backend.</div>}
  {stale&&<div className="text-sm text-amber-400">Last sample is older than 3 minutes. The backend may be asleep, busy, or stopped.</div>}
  <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-3">
   <Metric label="Website status" value={status?(labels[status]||status):"Pending"} detail={latest?`${latest.httpStatus?`HTTP ${latest.httpStatus} · `:""}${latest.detail||""}`:"Waiting for first check"} color={!status||stale?"var(--pg-muted)":success.has(status)?"var(--pg-green)":status==="BLOCKED"||status==="UNSUPPORTED"?"var(--pg-amber)":"var(--pg-red)"}/>
   <Metric label="Response time" value={latest?.httpStatus!=null&&latest.latencyMs!=null?`${latest.latencyMs} ms`:"—"} detail="DNS, connection, TLS and response headers"/>
   <Metric label="Availability · last 24h" value={data?.uptime24h==null?"—":`${data.uptime24h}%`} detail={`${data?.measured24h||0} measured checks · sample-based`}/>
   <Metric label="TLS certificate expiry" value={sslDays==null?"—":`${sslDays} days`} detail={latest?.sslExpiresAt?time(latest.sslExpiresAt):"Requires successful TLS validation"} color={sslDays!=null&&sslDays<14?"var(--pg-amber)":undefined}/>
  </div>
  <div className="bg-slate-950 border border-slate-800 rounded-lg p-4"><h3 className="text-sm font-semibold flex items-center gap-2 mb-3"><Activity className="w-4 h-4 text-sky-400"/> Website response latency (ms)</h3>
  {points.some(p=>p.latency!=null)?<div className="h-56"><ResponsiveContainer width="100%" height="100%"><AreaChart data={points}><CartesianGrid strokeDasharray="3 3" stroke="var(--pg-border)"/><XAxis dataKey="time" minTickGap={35} stroke="var(--pg-muted)" fontSize={10}/><YAxis stroke="var(--pg-muted)" fontSize={11}/><Tooltip contentStyle={{background:"var(--pg-panel)",borderColor:"var(--pg-border)",color:"var(--pg-text)"}}/><Area type="linear" dataKey="latency" name="Response time (ms)" stroke="var(--pg-accent)" fill="var(--pg-accent)" fillOpacity={0.1} dot={{r:2}} isAnimationActive={false}/></AreaChart></ResponsiveContainer></div>:<div className="h-40 flex flex-col justify-center items-center text-center gap-2 text-slate-400"><Activity className="w-6 h-6"/><p className="text-sm">{latest?"No successful HTTP response measurement yet.":"Waiting for the first automatic check…"}</p><p className="text-xs">No simulated or invented data.</p></div>}
  <p className="text-xs text-slate-400 mt-2">Last check: {time(latest?.checkedAt)}. Failed connections remain gaps in the chart. Redirects are not followed.</p></div>
  <div className="overflow-x-auto"><h3 className="text-sm font-semibold mb-2">Health check & downtime history</h3><table className="w-full text-left text-xs"><thead className="text-slate-400"><tr><th className="p-2">Time</th><th className="p-2">Result</th><th className="p-2">HTTP</th><th className="p-2">Response</th></tr></thead><tbody className="divide-y divide-slate-800">{(data?.checks||[]).slice(0,12).map(c=><tr key={c.id}><td className="p-2 whitespace-nowrap">{time(c.checkedAt)}</td><td className="p-2" style={{color:success.has(c.status)?"var(--pg-green)":"var(--pg-amber)"}}>{labels[c.status]||c.status}</td><td className="p-2">{c.httpStatus??"—"}</td><td className="p-2">{c.httpStatus!=null&&c.latencyMs!=null?`${c.latencyMs} ms`:"—"}</td></tr>)}</tbody></table>{!latest&&<p className="text-xs text-slate-400 p-2">No checks yet.</p>}</div>
  <div className="text-xs text-slate-400 flex gap-2 items-start"><ShieldCheck className="w-4 h-4 shrink-0"/><span>Health checks create Doctor alerts on failures, slow responses and upcoming certificate expiry. These checks cannot trigger automatic repository edits. Availability is measured from this backend, not from all locations.</span></div>
  {data?.gatewayApproved===false&&<div className="text-xs text-amber-400 flex gap-2 items-start"><AlertTriangle className="w-4 h-4 shrink-0"/> Gateway forwarding is not approved for this host. Website health monitoring still runs independently.</div>}
 </section>
}
