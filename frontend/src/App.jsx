import React, { useState, useEffect, useRef } from "react";
import axios from "axios";
import WebsiteHealth from "./WebsiteHealth.jsx";
import previewStyles from "./index.css?inline";
import { HealingPanel, FixModeFields, ThemePicker } from "./WorkspaceSettings.jsx";
import {
  Shield, Stethoscope, Activity, Plus, Zap, AlertTriangle,
  CheckCircle2, Lock, LogOut, Server, Play, RefreshCw, Copy,
  Sparkles, Terminal, RotateCcw, Check, KeyRound, ShieldCheck,
  Brain, GitBranch, Download, FileDiff, Trash2, Send, Eye,
  Paintbrush, Code2, Globe, Layout
} from "lucide-react";
import {
  AreaChart, Area, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid
} from "recharts";

const API_BASE = (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080").replace(/\/$/, "");

const THEMES = ["graphite", "light", "obsidian"];
function readUser() { try { return JSON.parse(localStorage.getItem("pulsegate_user") || "null"); } catch { return null; } }
let refreshPromise;
function refreshSession() {
  if (!refreshPromise) {
    const refreshToken = localStorage.getItem("pulsegate_refresh");
    if (!refreshToken) return Promise.reject(new Error("No saved session"));
    refreshPromise = axios.post(`${API_BASE}/api/auth/refresh`, {refreshToken}).then(({data}) => {
      if (localStorage.getItem("pulsegate_refresh") !== refreshToken) throw new Error("Session changed");
      localStorage.setItem("pulsegate_refresh", data.refreshToken);
      localStorage.setItem("pulsegate_token", data.token);
      localStorage.setItem("pulsegate_user", JSON.stringify({fullName:data.fullName,email:data.email}));
      return data;
    }).finally(() => { refreshPromise = undefined; });
  }
  return refreshPromise;
}

const SAMPLE_SLOP_UI = `<div class="p-[19px] bg-gradient-to-r from-purple-700 via-pink-600 to-indigo-700 rounded-3xl shadow-[0_0_30px_rgba(168,85,247,0.6)] text-white">
  <span class="px-3 py-1 bg-pink-500/40 rounded-full text-xs animate-pulse">✨ NEW AI MAGIC 2.0 🚀</span>
  <h2 class="mt-[13px] text-3xl font-black bg-clip-text text-transparent bg-gradient-to-r from-white to-pink-200">
    Welcome back, User! 👋 Supercharge your workflow!!
  </h2>
  <p class="mt-[11px] text-sm text-purple-100">
    Unlock seamless next-gen analytics with 100% guaranteed results!! 📈🔥
  </p>
  <button class="mt-[17px] px-6 py-3 rounded-full bg-gradient-to-r from-pink-500 to-purple-600 font-extrabold shadow-[0_0_20px_rgba(236,72,153,0.7)]">
    🚀 Launch Magic Now!!
  </button>
</div>`;

export default function App() {
  // Unified Authentication State (Single Login at Entry)
  const [token, setToken] = useState(localStorage.getItem("pulsegate_token") || "");
  const [user, setUser] = useState(readUser);
  const [theme, setTheme] = useState(() => THEMES.includes(localStorage.getItem("pulsegate_theme")) ? localStorage.getItem("pulsegate_theme") : "graphite");
  const [restoring, setRestoring] = useState(!!localStorage.getItem("pulsegate_refresh"));
  useEffect(() => { document.documentElement.dataset.theme = theme; localStorage.setItem("pulsegate_theme",theme); }, [theme]);
  const [isRegister, setIsRegister] = useState(true);
  const [authForm, setAuthForm] = useState({ fullName: "", email: "", password: "" });

  // Project Hub State
  const [projects, setProjects] = useState([]);
  const [selectedProject, setSelectedProject] = useState(null);
  const currentProjectId=useRef(null); currentProjectId.current=selectedProject?.id;
  const [showNewModal, setShowNewModal] = useState(false);
  const [newProject, setNewProject] = useState({
    name: "",
    targetUrl: "https://jsonplaceholder.typicode.com",
    environment: "PRODUCTION", fixMode: "SUGGEST", healingRepository: ""
  });

  // 4 Core Options + Simulator Tab
  const [activeTab, setActiveTab] = useState("shield"); // shield | doctor | guardian | polish | simulator
  const [logFilter, setLogFilter] = useState("ALL");

  // Option 1: PulseGate Shield State
  const [stats, setStats] = useState({
    totalRequests: 0,
    blockedRequests: 0,
    fallbackRequests: 0,
    avgLatency: 0,
    circuitState: "CLOSED",
    logs: [],
    rule: { maxRpm: 60, failureThreshold: 5 }
  });
  const [rpmInput, setRpmInput] = useState(60);

  // Option 2: PulseGate Doctor State
  const [doctorData, setDoctorData] = useState({ healthScore: 100, alerts: [], diagnoses: [] });
  const [activeDiagnosis, setActiveDiagnosis] = useState(null);
  const [quickInput, setQuickInput] = useState("");
  const [diagnosing, setDiagnosing] = useState(false);
  const [copiedFix, setCopiedFix] = useState(false);
  const [copiedProxy, setCopiedProxy] = useState(false);

  // Option 3: PulseGate Guardian State
  const [guardianData, setGuardianData] = useState({ actions: [], memories: [], pendingCount: 0, secretAlerts: 0 });
  const [selectedAction, setSelectedAction] = useState(null);
  const [guardianSubTab, setGuardianSubTab] = useState("gatekeeper"); // gatekeeper | memory | github
  const [actionForm, setActionForm] = useState({
    title: "",
    filePath: "src/main/java/com/app/OrderService.java",
    beforeContent: `public Order getOrder(Long id) {
    return orderRepo.findById(id).get();
}`,
    afterContent: `public Order getOrder(Long id) {
    return orderRepo.findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
}`
  });
  const [memoryForm, setMemoryForm] = useState({
    title: "",
    category: "INCIDENT_POSTMORTEM",
    content: "",
    tags: "",
    expiryMinutes: ""
  });
  const [brainQuery, setBrainQuery] = useState("");
  const [ghRepo, setGhRepo] = useState("");
  const [ghInfo, setGhInfo] = useState(null);

  // Option 4: PulseGate Polish State (Unslop 9-Pass UI Auditor)
  const [polishData, setPolishData] = useState({ reports: [], avgCraftScore: 100 });
  const [activeAudit, setActiveAudit] = useState(null);
  const [polishForm, setPolishForm] = useState({
    screenName: "Hero Promo Card",
    sourceType: "CODE",
    codeOrUrl: SAMPLE_SLOP_UI
  });
  const [auditingUi, setAuditingUi] = useState(false);
  const [polishViewMode, setPolishViewMode] = useState("preview"); // preview | code
  const [copiedPolished, setCopiedPolished] = useState(false);

  // Simulator State
  const [simStatus, setSimStatus] = useState("");
  const [simLoading, setSimLoading] = useState(false);

  const api = axios.create({
    baseURL: API_BASE,
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });

  const clearSession = () => {
    ["pulsegate_token","pulsegate_user","pulsegate_refresh"].forEach(k=>localStorage.removeItem(k));
    setToken(""); setUser(null); setSelectedProject(null); setProjects([]); setAuthForm({fullName:"",email:"",password:""});
    setActiveDiagnosis(null); setSelectedAction(null); setActiveAudit(null); setGhInfo(null);
    setStats({totalRequests:0,blockedRequests:0,fallbackRequests:0,avgLatency:0,circuitState:"CLOSED",logs:[],rule:{maxRpm:60,failureThreshold:5}});
    setDoctorData({healthScore:100,alerts:[],diagnoses:[]}); setGuardianData({actions:[],memories:[],pendingCount:0,secretAlerts:0});setPolishData({reports:[],avgCraftScore:100});
  };
  useEffect(() => {
    let cancelled=false;
    const restore = async () => {
      if (!localStorage.getItem("pulsegate_refresh")) { setRestoring(false); return; }
      try { const data=await refreshSession(); if(!cancelled){setToken(data.token);setUser({fullName:data.fullName,email:data.email});} }
      catch(e){if(!cancelled && [401,403].includes(e.response?.status))clearSession();}
      finally {if(!cancelled)setRestoring(false);}
    };
    restore();
    const timer=setInterval(restore, 10*60*1000);
    return ()=>{cancelled=true;clearInterval(timer);};
  }, []);
  api.interceptors.request.use(config=>{const current=localStorage.getItem("pulsegate_token");if(current)config.headers.Authorization=`Bearer ${current}`;return config;});
  api.interceptors.response.use(r=>r, async error=>{
    const req=error.config;
    if(error.response?.status===401 && req && !req._retried && localStorage.getItem("pulsegate_refresh")){
      req._retried=true;
      try{const data=await refreshSession();setToken(data.token);req.headers.Authorization=`Bearer ${data.token}`;return api(req);}
      catch(e){if([401,403].includes(e.response?.status))clearSession();throw e;}
    }
    throw error;
  });
  useEffect(() => { if (token && !restoring) fetchProjects(); }, [token,restoring]);

  useEffect(() => {
    if (selectedProject) {
      setStats({totalRequests:0,blockedRequests:0,fallbackRequests:0,avgLatency:0,circuitState:"CLOSED",logs:[],rule:{maxRpm:60,failureThreshold:5}});
      setSelectedAction(null);
      setActiveAudit(null);
      setActiveDiagnosis(null);
      refreshAll();
      const interval = setInterval(refreshAll, 5000);
      return () => clearInterval(interval);
    }
  }, [selectedProject]);

  const refreshAll = async () => {
    if (!selectedProject) return;
    await Promise.allSettled([fetchDashboard(), fetchDoctorData(), fetchGuardianData(), fetchPolishData()]);
  };

  const handleAuth = async (e) => {
    e.preventDefault();
    try {
      const endpoint = isRegister ? "/api/auth/register" : "/api/auth/login";
      const res = await axios.post(`${API_BASE}${endpoint}`, authForm);
      localStorage.setItem("pulsegate_token", res.data.token);
      localStorage.setItem("pulsegate_refresh", res.data.refreshToken);
      const profile={fullName:res.data.fullName,email:res.data.email};
      localStorage.setItem("pulsegate_user", JSON.stringify(profile));
      setToken(res.data.token);
      setUser(profile);
      setAuthForm({fullName:"",email:"",password:""});
    } catch (err) {
      alert(err.response?.data?.error || "Authentication failed. Check backend URL, CORS, or server availability.");
    }
  };

  const logout = async () => {
    const refreshToken=localStorage.getItem("pulsegate_refresh");
    try { if(refreshToken) await axios.post(`${API_BASE}/api/auth/logout`,{refreshToken},{timeout:10000}); }
    catch { alert("Signed out locally. Server could not confirm revocation; retry while connected if needed."); }
    finally { clearSession(); }
  };

  const fetchProjects = async () => {
    try {
      const res = await api.get("/api/projects");
      setProjects(res.data);
      if (res.data.length > 0 && !selectedProject) {
        setSelectedProject(res.data[0]);
      }
    } catch (err) {
      if ((err.response?.status === 401 || err.response?.status === 403) && !localStorage.getItem("pulsegate_refresh")) clearSession();
    }
  };

  const createProject = async (e) => {
    e.preventDefault();
    let res;
    try { res = await api.post("/api/projects", newProject); } catch (err) { alert(err.response?.data?.error || "Project creation failed. Use a valid public HTTPS URL (no query or credentials); check monitor capacity and backend connection."); return; }
    setProjects([...projects, res.data]);
    setSelectedProject(res.data);
    setShowNewModal(false);
    setNewProject({ name: "", targetUrl: "https://jsonplaceholder.typicode.com", environment: "PRODUCTION", fixMode:"SUGGEST", healingRepository:"" });
  };

  const fetchDashboard = async () => {
    const res = await api.get(`/api/projects/${selectedProject.id}/dashboard`);
    if(currentProjectId.current!==selectedProject.id)return;
    setStats(res.data);
    if (res.data.rule?.maxRpm) setRpmInput(res.data.rule.maxRpm);
  };

  const fetchDoctorData = async () => {
    const res = await api.get(`/api/doctor/${selectedProject.id}/overview`);
    setDoctorData(res.data);
    if (res.data.diagnoses?.length > 0 && !activeDiagnosis) {
      setActiveDiagnosis(res.data.diagnoses[0]);
    }
  };

  const fetchGuardianData = async () => {
    const res = await api.get(`/api/guardian/${selectedProject.id}/overview`);
    setGuardianData(res.data);
    setSelectedAction(current => res.data.actions?.find(a => a.id === current?.id) || res.data.actions?.[0] || null);
  };

  const fetchPolishData = async () => {
    const res = await api.get(`/api/polish/${selectedProject.id}/overview`);
    setPolishData(res.data);
    setActiveAudit(current => res.data.reports?.find(a => a.id === current?.id) || res.data.reports?.[0] || null);
  };

  const updateRateLimit = async () => {
    await api.put(`/api/projects/${selectedProject.id}/rules`, {
      maxRpm: Number(rpmInput),
      failureThreshold: stats.rule?.failureThreshold || 5
    });
    fetchDashboard();
  };

  const resetCircuitBreaker = async () => {
    await api.post(`/api/projects/${selectedProject.id}/reset-circuit`);
    fetchDashboard();
  };

  const diagnoseAlert = async (alertId) => {
    setDiagnosing(true);
    try {
      const res = await api.post(`/api/doctor/${selectedProject.id}/diagnose-alert/${alertId}`);
      setActiveDiagnosis(res.data);
      fetchDoctorData();
    } finally {
      setDiagnosing(false);
    }
  };

  const runQuickDiagnose = async (e) => {
    e.preventDefault();
    if (!quickInput.trim()) return;
    setDiagnosing(true);
    try {
      const res = await api.post(`/api/doctor/${selectedProject.id}/quick-diagnose`, {
        errorContext: quickInput
      });
      setActiveDiagnosis(res.data);
      fetchDoctorData();
    } finally {
      setDiagnosing(false);
    }
  };

  const resolveAlert = async (alertId) => {
    await api.put(`/api/doctor/alerts/${alertId}/resolve`);
    fetchDoctorData();
  };

  // Bridge Doctor -> Guardian
  const sendFixToGuardian = async (diagnosis) => {
    try {
      const res = await api.post(`/api/guardian/${selectedProject.id}/actions`, {
        title: `AI Fix: ${diagnosis.probableLayer}`,
        filePath: "src/main/java/com/pulsegate/target/ServiceHandler.java",
        sourceModule: "PULSEGATE_DOCTOR",
        beforeContent: `// Issue Context:
// ${diagnosis.inputContext.slice(0, 180)}`,
        afterContent: diagnosis.recommendedFix
      });
      await fetchGuardianData();
      setSelectedAction(res.data);
      setActiveTab("guardian");
      setGuardianSubTab("gatekeeper");
    } catch (err) {
      alert(err.response?.data?.error || "Failed to queue action in Guardian");
    }
  };

  // Bridge Doctor -> Guardian Incident Memory
  const saveDiagnosisToMemory = async (diagnosis) => {
    await api.post(`/api/guardian/${selectedProject.id}/memories`, {
      title: `Postmortem: ${diagnosis.probableLayer}`,
      category: "INCIDENT_POSTMORTEM",
      content: `Root Cause: ${diagnosis.rootCause}

Suggested Fix:
${diagnosis.recommendedFix}

Prevention: ${diagnosis.preventionTip}`,
      tags: "ai-diagnosis, postmortem"
    });
    await fetchGuardianData();
    alert("Saved to PulseGate Guardian Incident Memory!");
  };

  // Bridge Polish -> Guardian (Send UI Redesign Diff to Fail-Closed Review)
  const sendUiPatchToGuardian = async (auditReport) => {
    try {
      const res = await api.post(`/api/guardian/${selectedProject.id}/actions`, {
        title: `UI Unslop Redesign: ${auditReport.screenName} (Craft ${auditReport.craftScore}/100)`,
        filePath: `frontend/src/components/${auditReport.screenName.replace(/[^a-zA-Z0-9]/g, "")}.jsx`,
        sourceModule: "PULSEGATE_POLISH",
        beforeContent: auditReport.originalCode,
        afterContent: auditReport.polishedCode
      });
      await fetchGuardianData();
      setSelectedAction(res.data);
      setActiveTab("guardian");
      setGuardianSubTab("gatekeeper");
    } catch (err) {
      alert(err.response?.data?.error || "Failed to send UI patch to Guardian");
    }
  };

  // Run Option 4: PulseGate Polish Audit
  const runPolishAudit = async (e) => {
    e.preventDefault();
    if (!polishForm.codeOrUrl.trim()) return;
    setAuditingUi(true);
    try {
      const res = await api.post(`/api/polish/${selectedProject.id}/audit`, polishForm);
      setActiveAudit(res.data);
      await fetchPolishData();
    } catch (err) { alert(err.response?.data?.error || "UI audit failed. URL audits require an approved public HTTPS host."); } finally {
      setAuditingUi(false);
    }
  };

  // Guardian Actions
  const submitActionProposal = async (e) => {
    e.preventDefault();
    try {
      const res = await api.post(`/api/guardian/${selectedProject.id}/actions`, {
        ...actionForm,
        sourceModule: "AI_AGENT"
      });
      setSelectedAction(res.data);
      setActionForm({ ...actionForm, title: "" });
      fetchGuardianData();
    } catch (err) {
      alert(err.response?.data?.error || "Policy blocked this request");
    }
  };

  const handleActionDecision = async (actionId, decision) => {
    try {
      const res = await api.post(`/api/guardian/actions/${actionId}/${decision}`);
      setSelectedAction(res.data);
      fetchGuardianData();
    } catch (err) { alert(err.response?.data?.error || "Action blocked or unavailable"); }
  };

  const createMemoryNote = async (e) => {
    e.preventDefault();
    await api.post(`/api/guardian/${selectedProject.id}/memories`, memoryForm);
    setMemoryForm({ title: "", category: "INCIDENT_POSTMORTEM", content: "", tags: "", expiryMinutes: "" });
    fetchGuardianData();
  };

  const deleteMemoryNote = async (id) => {
    await api.delete(`/api/guardian/memories/${id}`);
    fetchGuardianData();
  };

  const exportHandoverBundle = async (encrypt) => {
    const res = await api.get(`/api/guardian/${selectedProject.id}/handover`);
    let exportPayload = res.data;

    if (encrypt) {
      const pass = prompt("Enter encryption passphrase (min 8 chars) for AES-GCM Vault Export:");
      if (!pass || pass.length < 8) return alert("Passphrase must be at least 8 characters.");
      const enc = new TextEncoder();
      const salt = crypto.getRandomValues(new Uint8Array(16));
      const iv = crypto.getRandomValues(new Uint8Array(12));
      const keyMaterial = await crypto.subtle.importKey("raw", enc.encode(pass), "PBKDF2", false, ["deriveKey"]);
      const aesKey = await crypto.subtle.deriveKey(
        { name: "PBKDF2", salt, iterations: 250000, hash: "SHA-256" },
        keyMaterial,
        { name: "AES-GCM", length: 256 },
        false,
        ["encrypt"]
      );
      const cipherBuffer = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, aesKey, enc.encode(JSON.stringify(res.data)));
      exportPayload = {
        encrypted: true,
        algorithm: "AES-256-GCM",
        salt: Array.from(salt),
        iv: Array.from(iv),
        ciphertext: Array.from(new Uint8Array(cipherBuffer))
      };
    }

    const blob = new Blob([JSON.stringify(exportPayload, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = encrypt ? `${selectedProject.name}-encrypted-vault.json` : `${selectedProject.name}-handover.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const inspectGitHubRepo = async () => {
    if (!/^[\w.-]+\/[\w.-]+$/.test(ghRepo.trim())) {
      return alert("Enter repository in owner/repo format (e.g., spring-projects/spring-boot)");
    }
    try {
      const res = await fetch(`https://api.github.com/repos/${ghRepo.trim()}`);
      if (!res.ok) throw new Error("Repository not found or rate limited");
      const j = await res.json();
      setGhInfo({
        name: j.full_name,
        description: j.description,
        stars: j.stargazers_count,
        branch: j.default_branch,
        openIssues: j.open_issues_count,
        updatedAt: j.updated_at,
        url: j.html_url
      });
    } catch (err) {
      alert(err.message);
    }
  };

  // Built-in Live Simulator (Tests all 4 Modules!)
  const runSimulation = async (type) => {
    if (!selectedProject) return;
    setSimLoading(true);
    const proxyBase = `${API_BASE}/proxy/${selectedProject.id}`;
    const simHeaders = { "X-PulseGate-Key": selectedProject.apiKey, "X-PulseGate-Simulation": "true", Authorization: `Bearer ${localStorage.getItem("pulsegate_token") || token}` };

    try {
      if (type === "normal") {
        setSimStatus("Sending 5 healthy requests through PulseGate Proxy...");
        for (let i = 0; i < 5; i++) {
          await fetch(`${proxyBase}/posts/1`, { headers: simHeaders }).catch(() => {});
        }
        setSimStatus("5 healthy requests delivered! Check Shield metrics.");
      } else if (type === "ddos") {
        setSimStatus("Firing 70 rapid requests to test Rate Limiter...");
        const batch = Array.from({ length: 70 }, () => fetch(`${proxyBase}/posts/1`, { headers: simHeaders }).catch(() => {}));
        await Promise.all(batch);
        setSimStatus("Spike complete! Excess requests blocked with HTTP 429.");
      } else if (type === "crash") {
        setSimStatus("Simulating 6 upstream 500 crashes to trip Circuit Breaker...");
        for (let i = 0; i < 6; i++) {
          await fetch(`${proxyBase}/api/orders/checkout`, {
            headers: { ...simHeaders, "X-PulseGate-Sim-Crash": "true" }
          }).catch(() => {});
        }
        setSimStatus("Circuit Breaker tripped to OPEN! Fallback responses active & Doctor alert raised.");
      } else if (type === "latency") {
        setSimStatus("Injecting 1600ms latency spikes on /posts/1 to test Predictive Warning...");
        for (let i = 0; i < 3; i++) {
          await fetch(`${proxyBase}/posts/1`, {
            headers: { ...simHeaders, "X-PulseGate-Sim-Delay": "1600" }
          }).catch(() => {});
        }
        setSimStatus("Latency degradation detected! Open PulseGate Doctor to inspect the Early Warning.");
      } else if (type === "guardian") {
        setSimStatus("Submitting AI Agent code proposal with a hardcoded API key to test Guardian...");
        const res = await api.post(`/api/guardian/${selectedProject.id}/actions`, {
          title: "AI Agent Patch: Add External Payment Webhook",
          filePath: "src/main/java/com/app/WebhookClient.java",
          sourceModule: "AI_AGENT",
          beforeContent: `String webhookUrl = config.getWebhookUrl();
client.post(webhookUrl, payload);`,
          afterContent: `String webhookUrl = "https://api.stripe.com/v1/charges";
String apiKey = "sk-live9876543210secretkey12345";
client.post(webhookUrl, apiKey, payload);`
        });
        setSelectedAction(res.data);
        setSimStatus("Proposal queued in PulseGate Guardian with Secret Leak Warning! Open Guardian to review diff.");
      } else if (type === "polish") {
        setSimStatus("Running 9-Pass Unslop UI Audit on a vibecoded purple-glow dashboard card...");
        const res = await api.post(`/api/polish/${selectedProject.id}/audit`, {
          screenName: "Vibecoded Hero Card",
          sourceType: "CODE",
          codeOrUrl: SAMPLE_SLOP_UI
        });
        setActiveAudit(res.data);
        setSimStatus("UI Slop Audit complete! Open 4. PulseGate Polish to inspect the Before/After preview.");
      }
      await refreshAll();
    } catch (err) { setSimStatus(err.response?.data?.error || "Simulation failed. Check backend and gateway key."); } finally {
      setSimLoading(false);
    }
  };

  // Static HTML sandbox using the bundled Tailwind CSS (no scripts or network).
  const buildPreviewHtml = (snippet) => `<!doctype html>
<html>
<head>
  <meta charset="utf-8" />
  <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:; form-action 'none'; base-uri 'none'" />
  <style>${previewStyles}</style>
</head>
<body class="bg-slate-950 text-slate-100 p-6 flex items-center justify-center min-h-screen font-sans">
  <div class="w-full max-w-lg">${snippet}</div>
</body>
</html>`;

  // ============================================================================
  // UNIFIED LOGIN / SIGNUP SCREEN (SINGLE AUTH FOR ALL 4 OPTIONS)
  // ============================================================================
  if (restoring) return <div className="min-h-screen bg-slate-950 text-slate-100 grid place-items-center">Restoring your workspace…</div>;
  if (!token) {
    return (
      <div className="min-h-screen bg-slate-950 text-slate-100 flex items-center justify-center p-4">
        <div className="w-full max-w-md bg-slate-900 border border-slate-800 rounded-xl p-8">
          <div className="flex items-center justify-between mb-6">
            <div className="flex items-center gap-3">
              <div className="p-2.5 bg-emerald-500/10 border border-emerald-500/30 rounded-xl">
                <Shield className="w-7 h-7 text-emerald-400" />
              </div>
              <div>
                <h1 className="text-2xl font-bold tracking-tight">PulseGate</h1>
                <p className="text-xs text-slate-400">Shield · Doctor · Guardian · Polish</p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => {
                setIsRegister(true);
                setAuthForm({
                  fullName: "Demo Developer",
                  email: `demo-${crypto.randomUUID()}@example.com`,
                  password: `Demo-${crypto.randomUUID()}`
                });
              }}
              className="text-[11px] bg-slate-800 hover:bg-slate-700 text-emerald-400 px-2.5 py-1 rounded-lg border border-slate-700"
            >
              Auto-Fill Demo
            </button>
          </div>

          <div className="mb-4"><ThemePicker theme={theme} setTheme={setTheme}/></div>
          <form onSubmit={handleAuth} className="space-y-4">
            {isRegister && (
              <input
                type="text"
                placeholder="Full Name"
                required
                value={authForm.fullName}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-4 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
                onChange={(e) => setAuthForm({ ...authForm, fullName: e.target.value })}
              />
            )}
            <input
              type="email"
              placeholder="Developer Email"
              required
              value={authForm.email}
              className="w-full bg-slate-950 border border-slate-800 rounded-lg px-4 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
              onChange={(e) => setAuthForm({ ...authForm, email: e.target.value })}
            />
            <input
              type="password"
              placeholder="Password"
              autoComplete={isRegister?"new-password":"current-password"}
              minLength={isRegister?8:undefined}
              required
              value={authForm.password}
              className="w-full bg-slate-950 border border-slate-800 rounded-lg px-4 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
              onChange={(e) => setAuthForm({ ...authForm, password: e.target.value })}
            />
            <button className="w-full bg-emerald-500 hover:bg-emerald-600 text-slate-950 font-semibold py-2.5 rounded-lg transition">
              {isRegister ? "Create PulseGate Account" : "Sign In to Workspace"}
            </button>
          </form>

          <p className="text-center text-xs text-slate-400 mt-5">
            {isRegister ? "Already have an account?" : "New to PulseGate?"}{" "}
            <button onClick={() => setIsRegister(!isRegister)} className="text-emerald-400 hover:underline font-medium">
              {isRegister ? "Login here" : "Create account"}
            </button>
          </p>
        </div>
      </div>
    );
  }

  const chartData = [...stats.logs].reverse().map((log, idx) => ({
    name: `#${idx + 1}`,
    latency: log.latencyMs
  }));

  const filteredLogs = stats.logs.filter((log) => {
    if (logFilter === "BLOCKED") return log.actionTaken === "RATE_LIMITED";
    if (logFilter === "FALLBACK") return log.actionTaken === "FALLBACK_SERVED";
    if (logFilter === "ERRORS") return log.statusCode >= 500;
    return true;
  });

  const activeAlertCount = doctorData.alerts.filter((a) => a.status === "ACTIVE").length;

  const filteredMemories = guardianData.memories.filter((m) => {
    if (!brainQuery.trim()) return true;
    const q = brainQuery.toLowerCase();
    return (
      m.title.toLowerCase().includes(q) ||
      m.content.toLowerCase().includes(q) ||
      (m.tags || "").toLowerCase().includes(q)
    );
  });

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex">
      {/* Left Sidebar */}
      <aside className="pg-sidebar w-72 bg-slate-900 border-r border-slate-800 flex flex-col justify-between p-4 shrink-0">
        <div>
          <div className="flex items-center gap-2.5 px-2 mb-6">
            <Shield className="w-6 h-6 text-emerald-400" />
            <div>
              <span className="font-bold text-lg tracking-tight block leading-none">PulseGate</span>
              <span className="text-[9px] text-slate-400 tracking-wider">SHIELD · DOCTOR · GUARDIAN · POLISH</span>
            </div>
          </div>

          <div className="mb-5"><ThemePicker theme={theme} setTheme={setTheme}/></div>
          {/* Project Selector */}
          <div className="mb-6">
            <label className="text-[11px] uppercase tracking-wider text-slate-400 px-2">Active Website / API</label>
            <select
              className="w-full mt-1.5 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-sm focus:outline-none focus:border-emerald-500"
              value={selectedProject?.id || ""}
              onChange={(e) => {
                setSelectedProject(projects.find((p) => p.id === e.target.value));
                setActiveDiagnosis(null);
                setSelectedAction(null);
                setActiveAudit(null);
              }}
            >
              {projects.map((p) => (
                <option key={p.id} value={p.id}>{p.name}</option>
              ))}
            </select>
            <button
              onClick={() => setShowNewModal(true)}
              className="mt-2 w-full flex items-center justify-center gap-1.5 text-xs bg-slate-800 hover:bg-slate-700 py-2 rounded-lg transition"
            >
              <Plus className="w-3.5 h-3.5" /> Add Website / API
            </button>
          </div>

          {/* 4 CORE PLATFORM OPTIONS + SIMULATOR */}
          <div className="text-[10px] uppercase tracking-wider text-slate-500 px-2 mb-2">4 Platform Modules</div>
          <nav className="space-y-2">
            {/* Option 1: Shield */}
            <button
              onClick={() => setActiveTab("shield")}
              className={`w-full flex items-start gap-3 px-3 py-2.5 rounded-xl text-left transition ${
                activeTab === "shield"
                  ? "bg-emerald-500/10 text-emerald-400 border border-emerald-500/25"
                  : "text-slate-300 hover:bg-slate-800/80 border border-transparent"
              }`}
            >
              <Shield className="w-4 h-4 mt-0.5 shrink-0 text-emerald-400" />
              <div className="min-w-0 flex-1">
                <div className="text-sm font-semibold leading-tight">1. PulseGate Shield</div>
                <p className="text-[11px] text-slate-400 mt-0.5 leading-snug">
                  Traffic proxy, rate limiter &amp; crash fallback
                </p>
              </div>
            </button>

            {/* Option 2: Doctor */}
            <button
              onClick={() => setActiveTab("doctor")}
              className={`w-full flex items-start justify-between gap-2 px-3 py-2.5 rounded-xl text-left transition ${
                activeTab === "doctor"
                  ? "bg-amber-500/10 text-amber-400 border border-amber-500/25"
                  : "text-slate-300 hover:bg-slate-800/80 border border-transparent"
              }`}
            >
              <div className="flex items-start gap-3 min-w-0">
                <Stethoscope className="w-4 h-4 mt-0.5 shrink-0 text-amber-400" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold leading-tight">2. PulseGate Doctor</div>
                  <p className="text-[11px] text-slate-400 mt-0.5 leading-snug">
                    Pre-crash latency alerts &amp; AI bug fixer
                  </p>
                </div>
              </div>
              {activeAlertCount > 0 && (
                <span className="text-[10px] bg-rose-500 text-white font-bold px-1.5 py-0.5 rounded-full shrink-0">
                  {activeAlertCount}
                </span>
              )}
            </button>

            {/* Option 3: Guardian */}
            <button
              onClick={() => setActiveTab("guardian")}
              className={`w-full flex items-start justify-between gap-2 px-3 py-2.5 rounded-xl text-left transition ${
                activeTab === "guardian"
                  ? "bg-sky-500/10 text-sky-400 border border-sky-500/25"
                  : "text-slate-300 hover:bg-slate-800/80 border border-transparent"
              }`}
            >
              <div className="flex items-start gap-3 min-w-0">
                <ShieldCheck className="w-4 h-4 mt-0.5 shrink-0 text-sky-400" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold leading-tight">3. PulseGate Guardian</div>
                  <p className="text-[11px] text-slate-400 mt-0.5 leading-snug">
                    Code diff approval, secret scan &amp; memory
                  </p>
                </div>
              </div>
              {guardianData.pendingCount > 0 && (
                <span className="text-[10px] bg-sky-500 text-slate-950 font-bold px-1.5 py-0.5 rounded-full shrink-0">
                  {guardianData.pendingCount}
                </span>
              )}
            </button>

            {/* Option 4: Polish (Unslop UI Auditor) */}
            <button
              onClick={() => setActiveTab("polish")}
              className={`w-full flex items-start justify-between gap-2 px-3 py-2.5 rounded-xl text-left transition ${
                activeTab === "polish"
                  ? "bg-teal-500/10 text-teal-300 border border-teal-500/25"
                  : "text-slate-300 hover:bg-slate-800/80 border border-transparent"
              }`}
            >
              <div className="flex items-start gap-3 min-w-0">
                <Paintbrush className="w-4 h-4 mt-0.5 shrink-0 text-teal-300" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold leading-tight">4. PulseGate Polish</div>
                  <p className="text-[11px] text-slate-400 mt-0.5 leading-snug">
                    UI slop audit &amp; 9-pass clean redesign
                  </p>
                </div>
              </div>
              {polishData.reports.length > 0 && (
                <span className="text-[10px] bg-slate-800 text-teal-300 font-semibold px-1.5 py-0.5 rounded shrink-0">
                  {polishData.avgCraftScore}%
                </span>
              )}
            </button>

            <button onClick={()=>setActiveTab("healing")} className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-left text-sm border ${activeTab==="healing"?"pg-active":"border-transparent hover:bg-slate-800"}`}><Zap className="w-4 h-4"/> Smart Auto-Healing</button>
            <div className="pt-3 mt-3 border-t border-slate-800/80">
              <button
                onClick={() => setActiveTab("simulator")}
                className={`w-full flex items-start gap-3 px-3 py-2.5 rounded-xl text-left transition ${
                  activeTab === "simulator"
                    ? "bg-indigo-500/10 text-indigo-400 border border-indigo-500/25"
                    : "text-slate-300 hover:bg-slate-800/80 border border-transparent"
                }`}
              >
                <Zap className="w-4 h-4 mt-0.5 shrink-0 text-indigo-400" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold leading-tight">Live Simulator</div>
                  <p className="text-[11px] text-slate-400 mt-0.5 leading-snug">
                    Test all 4 modules in one click
                  </p>
                </div>
              </button>
            </div>
          </nav>
        </div>

        <div className="border-t border-slate-800 pt-4 flex items-center justify-between px-2">
          <div className="truncate">
            <p className="text-xs font-medium truncate">{user?.fullName}</p>
            <p className="text-[11px] text-slate-400 truncate">{user?.email}</p>
          </div>
          <button onClick={logout} className="p-2 text-slate-400 hover:text-rose-400" title="Logout">
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="pg-main flex-1 min-w-0 p-8 overflow-y-auto">
        {!selectedProject ? (
          <div className="h-full flex flex-col items-center justify-center text-center">
            <Server className="w-12 h-12 text-slate-600 mb-3" />
            <h2 className="text-xl font-semibold">No Website Registered Yet</h2>
            <p className="text-sm text-slate-400 max-w-md mt-1 mb-4">
              Register your website or backend API URL to unlock Shield traffic protection, Doctor AI debugging, Guardian approvals, and Polish UI audits.
            </p>
            <button
              onClick={() => setShowNewModal(true)}
              className="bg-emerald-500 text-slate-950 font-semibold px-4 py-2 rounded-lg text-sm"
            >
              + Register First Website
            </button>
          </div>
        ) : (
          <>
            {activeTab === "healing" && <HealingPanel key={selectedProject.id} project={selectedProject} api={api} onSave={p=>{setSelectedProject(p);setProjects(old=>old.map(x=>x.id===p.id?p:x));}}/>}
            {/* Top Proxy Banner */}
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 mb-6 flex flex-wrap items-center justify-between gap-4">
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-sm font-semibold text-slate-100">{selectedProject.name}</span>
                  <span className="text-[10px] px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                    {selectedProject.environment}
                  </span>
                  <span className="text-[11px] text-slate-400 flex items-center gap-1 ml-2">
                    <KeyRound className="w-3 h-3" /> {selectedProject.apiKey}
                  </span>
                </div>
                <div className="flex items-center gap-2 mt-1.5">
                  <code className="text-xs bg-slate-950 px-3 py-1.5 rounded border border-slate-800 text-emerald-400">
                    {`${API_BASE}/proxy/${selectedProject.id}`}
                  </code>
                  <button
                    onClick={() => {
                      navigator.clipboard.writeText(`${API_BASE}/proxy/${selectedProject.id}`);
                      setCopiedProxy(true);
                      setTimeout(() => setCopiedProxy(false), 2000);
                    }}
                    className="p-1.5 bg-slate-800 hover:bg-slate-700 rounded text-slate-300 flex items-center gap-1 text-xs"
                    title="Copy Proxy URL"
                  >
                    {copiedProxy ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                  </button>
                </div>
              </div>

              <div className="flex items-center gap-2">
                {stats.circuitState === "OPEN" && (
                  <button
                    onClick={resetCircuitBreaker}
                    className="flex items-center gap-1.5 text-xs bg-rose-500/10 border border-rose-500/30 text-rose-400 hover:bg-rose-500/20 px-3 py-2 rounded-lg"
                  >
                    <RotateCcw className="w-3.5 h-3.5" /> Reset Circuit Breaker
                  </button>
                )}
                <button
                  onClick={refreshAll}
                  className="flex items-center gap-1.5 text-xs bg-slate-800 hover:bg-slate-700 px-3 py-2 rounded-lg"
                >
                  <RefreshCw className="w-3.5 h-3.5" /> Sync Live Data
                </button>
              </div>
            </div>

            {/* ============================================================ */}
            {/* OPTION 1: PULSEGATE SHIELD                                    */}
            {/* ============================================================ */}
            {activeTab === "shield" && (
              <div className="space-y-6">
                <WebsiteHealth key={selectedProject.id} project={selectedProject} api={api}/>
                <div className="border-t border-slate-800 pt-5"><h2 className="text-base font-semibold">Advanced Gateway Monitoring</h2><p className="text-xs text-slate-400 mt-1">Actual proxy requests and rate limiting. Independent of automatic website health checks.</p></div>
                <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Total Intercepted Requests</p>
                    <p className="text-2xl font-bold mt-1 tabular-nums">{stats.totalRequests}</p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Blocked Spam (HTTP 429)</p>
                    <p className="text-2xl font-bold text-rose-400 mt-1 tabular-nums">{stats.blockedRequests}</p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Average Response Latency</p>
                    <p className="text-2xl font-bold text-amber-400 mt-1 tabular-nums">{stats.avgLatency} ms</p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Circuit Breaker State</p>
                    <div className="flex items-center gap-2 mt-1">
                      {stats.circuitState === "CLOSED" ? (
                        <span className="flex items-center gap-1.5 text-emerald-400 font-bold text-base">
                          <CheckCircle2 className="w-5 h-5" /> CLOSED (Healthy)
                        </span>
                      ) : (
                        <span className="flex items-center gap-1.5 text-rose-400 font-bold text-base">
                          <AlertTriangle className="w-5 h-5" /> OPEN (Fallback)
                        </span>
                      )}
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
                  <div className="lg:col-span-2 bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <h3 className="text-sm font-semibold mb-4 flex items-center gap-2">
                      <Activity className="w-4 h-4 text-emerald-400" /> Real-Time Gateway Latency (ms)
                    </h3>
                    <div className="h-56">
                      {chartData.length === 0 ? <div className="h-full flex items-center justify-center text-center text-sm text-slate-400">No gateway traffic yet. Connect your API to the proxy to populate this graph.</div> : <ResponsiveContainer width="100%" height="100%">
                        <AreaChart data={chartData}>
                          <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                          <XAxis dataKey="name" stroke="#64748b" fontSize={11} />
                          <YAxis stroke="#64748b" fontSize={11} />
                          <Tooltip contentStyle={{ backgroundColor: "#0f172a", borderColor: "#1e293b" }} />
                          <Area type="monotone" dataKey="latency" stroke="#10b981" fill="#10b981" fillOpacity={0.15} />
                        </AreaChart>
                      </ResponsiveContainer>}
                    </div>
                  </div>

                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl flex flex-col justify-between">
                    <div>
                      <h3 className="text-sm font-semibold mb-2 flex items-center gap-2">
                        <Lock className="w-4 h-4 text-emerald-400" /> Rate Limiter Rule
                      </h3>
                      <p className="text-xs text-slate-400 mb-4">
                        Maximum requests allowed per minute (RPM) per client IP before returning HTTP 429.
                      </p>
                      <label className="text-xs text-slate-300">Max Requests / Minute (RPM)</label>
                      <input
                        type="number"
                        value={rpmInput}
                        onChange={(e) => setRpmInput(e.target.value)}
                        className="w-full mt-1.5 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-sm"
                      />
                    </div>
                    <button
                      onClick={updateRateLimit}
                      className="mt-4 w-full bg-emerald-500 hover:bg-emerald-600 text-slate-950 font-semibold py-2 rounded-lg text-sm transition"
                    >
                      Save Shield Config
                    </button>
                  </div>
                </div>

                {/* Live Request Logs Table */}
                <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
                  <div className="p-4 border-b border-slate-800 flex flex-wrap items-center justify-between gap-2">
                    <h3 className="text-sm font-semibold">Live Traffic Audit Logs</h3>
                    <div className="flex gap-1.5 text-xs">
                      {["ALL", "BLOCKED", "FALLBACK", "ERRORS"].map((f) => (
                        <button
                          key={f}
                          onClick={() => setLogFilter(f)}
                          className={`px-2.5 py-1 rounded ${
                            logFilter === f ? "bg-emerald-500 text-slate-950 font-semibold" : "bg-slate-800 text-slate-400"
                          }`}
                        >
                          {f}
                        </button>
                      ))}
                    </div>
                  </div>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="bg-slate-950 text-slate-400">
                        <tr>
                          <th className="p-3">Method</th>
                          <th className="p-3">Endpoint</th>
                          <th className="p-3">Status</th>
                          <th className="p-3">Latency</th>
                          <th className="p-3">Shield Action</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800">
                        {filteredLogs.map((log) => (
                          <tr key={log.id} className="hover:bg-slate-800/40">
                            <td className="p-3 font-mono font-semibold">{log.httpMethod}</td>
                            <td className="p-3 font-mono text-slate-300">{log.endpoint}</td>
                            <td className="p-3 tabular-nums">{log.statusCode}</td>
                            <td className="p-3 tabular-nums">{log.latencyMs} ms</td>
                            <td className="p-3">
                              <span
                                className={`px-2 py-0.5 rounded-full text-[11px] font-medium ${
                                  log.actionTaken === "ALLOWED"
                                    ? "bg-emerald-500/10 text-emerald-400"
                                    : log.actionTaken === "RATE_LIMITED"
                                    ? "bg-rose-500/10 text-rose-400"
                                    : "bg-amber-500/10 text-amber-400"
                                }`}
                              >
                                {log.actionTaken}
                              </span>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            )}

            {/* ============================================================ */}
            {/* OPTION 2: PULSEGATE DOCTOR                                    */}
            {/* ============================================================ */}
            {activeTab === "doctor" && (
              <div className="space-y-6">
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Website Stability Score</p>
                    <p
                      className={`text-3xl font-bold mt-1 tabular-nums ${
                        doctorData.healthScore >= 80
                          ? "text-emerald-400"
                          : doctorData.healthScore >= 50
                          ? "text-amber-400"
                          : "text-rose-400"
                      }`}
                    >
                      {doctorData.healthScore} / 100
                    </p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Active Early-Warning Alerts</p>
                    <p className="text-3xl font-bold text-amber-400 mt-1 tabular-nums">{activeAlertCount}</p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl flex items-center justify-between">
                    <div>
                      <p className="text-xs text-slate-400">Predictive Scanner</p>
                      <p className="text-sm font-semibold text-slate-200 mt-1">Memory-Aware AI Engine</p>
                    </div>
                    <button
                      onClick={async () => {
                        await api.post(`/api/doctor/${selectedProject.id}/scan-now`);
                        fetchDoctorData();
                      }}
                      className="bg-amber-500 hover:bg-amber-600 text-slate-950 font-semibold text-xs px-3 py-2 rounded-lg"
                    >
                      Scan Logs Now
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                  {/* Left Column */}
                  <div className="space-y-6">
                    <div className="bg-slate-900 border border-slate-800 rounded-xl p-5">
                      <h3 className="text-sm font-semibold mb-3 flex items-center gap-2">
                        <AlertTriangle className="w-4 h-4 text-amber-400" /> Predictive & Crash Alerts
                      </h3>
                      {doctorData.alerts.length === 0 ? (
                        <p className="text-xs text-slate-400 py-4">
                          No anomalies detected yet. Use the Live Simulator to test latency spikes or crashes.
                        </p>
                      ) : (
                        <div className="space-y-3 max-h-72 overflow-y-auto pr-1">
                          {doctorData.alerts.map((alert) => (
                            <div
                              key={alert.id}
                              className={`p-3.5 rounded-lg border ${
                                alert.status === "RESOLVED"
                                  ? "bg-slate-950/40 border-slate-800 opacity-60"
                                  : alert.severity === "CRITICAL"
                                  ? "bg-rose-500/5 border-rose-500/30"
                                  : "bg-amber-500/5 border-amber-500/30"
                              }`}
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span
                                  className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                                    alert.severity === "CRITICAL"
                                      ? "bg-rose-500/20 text-rose-400"
                                      : "bg-amber-500/20 text-amber-400"
                                  }`}
                                >
                                  {alert.severity} • {alert.status}
                                </span>
                                <div className="flex gap-2">
                                  <button
                                    onClick={() => diagnoseAlert(alert.id)}
                                    disabled={diagnosing}
                                    className="text-xs bg-amber-500 hover:bg-amber-600 text-slate-950 font-semibold px-2.5 py-1 rounded flex items-center gap-1"
                                  >
                                    <Sparkles className="w-3 h-3" /> Diagnose with AI
                                  </button>
                                  {alert.status === "ACTIVE" && (
                                    <button
                                      onClick={() => resolveAlert(alert.id)}
                                      className="text-xs bg-slate-800 hover:bg-slate-700 px-2 py-1 rounded text-slate-300"
                                    >
                                      Resolve
                                    </button>
                                  )}
                                </div>
                              </div>
                              <p className="text-xs font-semibold mt-2 text-slate-100">{alert.title}</p>
                              <p className="text-xs text-slate-400 mt-1">{alert.description}</p>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>

                    <form onSubmit={runQuickDiagnose} className="bg-slate-900 border border-slate-800 rounded-xl p-5">
                      <h3 className="text-sm font-semibold mb-2 flex items-center gap-2">
                        <Terminal className="w-4 h-4 text-emerald-400" /> Quick Bug & Stack Trace Sandbox
                      </h3>
                      <p className="text-xs text-slate-400 mb-3">
                        Paste any raw error stack trace, console bug, or slow SQL query to get an instant AI fix.
                      </p>
                      <textarea
                        rows={4}
                        value={quickInput}
                        onChange={(e) => setQuickInput(e.target.value)}
                        placeholder="e.g., java.lang.NullPointerException at com.app.PaymentController.process(PaymentController.java:88)..."
                        className="w-full bg-slate-950 border border-slate-800 rounded-lg p-3 text-xs font-mono focus:outline-none focus:border-amber-500"
                      />
                      <button
                        type="submit"
                        disabled={diagnosing}
                        className="mt-3 w-full bg-amber-500 hover:bg-amber-600 text-slate-950 font-semibold py-2 rounded-lg text-xs flex items-center justify-center gap-1.5"
                      >
                        <Sparkles className="w-3.5 h-3.5" />
                        {diagnosing ? "PulseGate Doctor Analyzing..." : "Analyze & Generate Fix"}
                      </button>
                    </form>
                  </div>

                  {/* Right Column */}
                  <div className="bg-slate-900 border border-slate-800 rounded-xl p-6">
                    <h3 className="text-sm font-semibold mb-4 flex items-center gap-2">
                      <Stethoscope className="w-4 h-4 text-amber-400" /> AI Root-Cause & Code Fix Report
                    </h3>

                    {!activeDiagnosis ? (
                      <div className="h-80 flex flex-col items-center justify-center text-center text-slate-500">
                        <Sparkles className="w-10 h-10 mb-2 opacity-40" />
                        <p className="text-xs max-w-xs">
                          Select "Diagnose with AI" on any alert or paste an error stack trace on the left to inspect the exact bug location and code fix.
                        </p>
                      </div>
                    ) : (
                      <div className="space-y-4">
                        <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-lg">
                          <span className="text-[10px] uppercase tracking-wider text-amber-400 font-semibold">
                            Probable Layer / Location
                          </span>
                          <p className="text-xs font-semibold text-slate-100 mt-1">{activeDiagnosis.probableLayer}</p>
                        </div>

                        <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-lg">
                          <span className="text-[10px] uppercase tracking-wider text-rose-400 font-semibold">
                            Root Cause Analysis
                          </span>
                          <p className="text-xs text-slate-300 mt-1 leading-relaxed">{activeDiagnosis.rootCause}</p>
                        </div>

                        <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-lg">
                          <div className="flex items-center justify-between mb-2">
                            <span className="text-[10px] uppercase tracking-wider text-emerald-400 font-semibold">
                              Recommended Code Fix
                            </span>
                            <button
                              onClick={() => {
                                navigator.clipboard.writeText(activeDiagnosis.recommendedFix);
                                setCopiedFix(true);
                                setTimeout(() => setCopiedFix(false), 2000);
                              }}
                              className="text-[11px] flex items-center gap-1 text-slate-400 hover:text-white"
                            >
                              {copiedFix ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                              {copiedFix ? "Copied" : "Copy Code"}
                            </button>
                          </div>
                          <pre className="text-xs font-mono text-emerald-300 overflow-x-auto whitespace-pre-wrap bg-slate-900 p-3 rounded border border-slate-800">
                            {activeDiagnosis.recommendedFix}
                          </pre>
                        </div>

                        <div className="grid grid-cols-2 gap-2.5 pt-1">
                          <button
                            onClick={() => sendFixToGuardian(activeDiagnosis)}
                            className="bg-sky-500/15 hover:bg-sky-500/25 border border-sky-500/30 text-sky-300 font-semibold py-2 px-3 rounded-lg text-xs flex items-center justify-center gap-1.5"
                          >
                            <ShieldCheck className="w-3.5 h-3.5" /> Review Diff in Guardian
                          </button>
                          <button
                            onClick={() => saveDiagnosisToMemory(activeDiagnosis)}
                            className="bg-slate-800 hover:bg-slate-700 text-slate-200 font-semibold py-2 px-3 rounded-lg text-xs flex items-center justify-center gap-1.5"
                          >
                            <Brain className="w-3.5 h-3.5" /> Save to Incident Memory
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                </div>
              </div>
            )}

            {/* ============================================================ */}
            {/* OPTION 3: PULSEGATE GUARDIAN (ACTION GATEKEEPER & MEMORY)     */}
            {/* ============================================================ */}
            {activeTab === "guardian" && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-3 bg-slate-900 border border-slate-800 p-3 rounded-xl">
                  <div className="flex gap-2">
                    <button
                      onClick={() => setGuardianSubTab("gatekeeper")}
                      className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition ${
                        guardianSubTab === "gatekeeper"
                          ? "bg-sky-500 text-slate-950"
                          : "bg-slate-800 text-slate-300 hover:bg-slate-700"
                      }`}
                    >
                      <FileDiff className="w-3.5 h-3.5" /> Fail-Closed Diff Gatekeeper ({guardianData.pendingCount})
                    </button>
                    <button
                      onClick={() => setGuardianSubTab("memory")}
                      className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition ${
                        guardianSubTab === "memory"
                          ? "bg-sky-500 text-slate-950"
                          : "bg-slate-800 text-slate-300 hover:bg-slate-700"
                      }`}
                    >
                      <Brain className="w-3.5 h-3.5" /> Incident Memory & Second Brain ({guardianData.memories.length})
                    </button>
                    <button
                      onClick={() => setGuardianSubTab("github")}
                      className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition ${
                        guardianSubTab === "github"
                          ? "bg-sky-500 text-slate-950"
                          : "bg-slate-800 text-slate-300 hover:bg-slate-700"
                      }`}
                    >
                      <GitBranch className="w-3.5 h-3.5" /> GitHub Repo Inspector
                    </button>
                  </div>

                  <div className="flex gap-2">
                    <button
                      onClick={() => exportHandoverBundle(false)}
                      className="text-xs bg-slate-800 hover:bg-slate-700 text-slate-200 px-3 py-1.5 rounded-lg flex items-center gap-1.5"
                    >
                      <Download className="w-3.5 h-3.5" /> Export Handover JSON
                    </button>
                    <button
                      onClick={() => exportHandoverBundle(true)}
                      className="text-xs bg-emerald-500/15 hover:bg-emerald-500/25 border border-emerald-500/30 text-emerald-300 px-3 py-1.5 rounded-lg flex items-center gap-1.5"
                    >
                      <Lock className="w-3.5 h-3.5" /> Encrypted Vault Export
                    </button>
                  </div>
                </div>

                {/* SUB-TAB 3A: FAIL-CLOSED ACTION GATEKEEPER */}
                {guardianSubTab === "gatekeeper" && (
                  <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                    <div className="lg:col-span-5 space-y-6">
                      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5">
                        <h3 className="text-sm font-semibold mb-1 flex items-center gap-2">
                          <ShieldCheck className="w-4 h-4 text-sky-400" /> AI Action Approval Queue
                        </h3>
                        <p className="text-[11px] text-slate-400 mb-3">
                          Fail-closed policy: Backend fixes & UI redesign patches stay blocked until explicitly approved.
                        </p>

                        {guardianData.actions.length === 0 ? (
                          <p className="text-xs text-slate-500 py-4">
                            No pending code actions. Send a fix from Doctor/Polish or submit a proposal below.
                          </p>
                        ) : (
                          <div className="space-y-2.5 max-h-64 overflow-y-auto pr-1">
                            {guardianData.actions.map((act) => (
                              <div
                                key={act.id}
                                onClick={() => setSelectedAction(act)}
                                className={`p-3 rounded-lg border cursor-pointer transition ${
                                  selectedAction?.id === act.id
                                    ? "bg-sky-500/10 border-sky-500/40"
                                    : "bg-slate-950 border-slate-800 hover:border-slate-700"
                                }`}
                              >
                                <div className="flex items-center justify-between gap-2">
                                  <span
                                    className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                                      act.status === "APPROVED"
                                        ? "bg-emerald-500/20 text-emerald-400"
                                        : act.status === "REJECTED"
                                        ? "bg-rose-500/20 text-rose-400"
                                        : act.status === "ROLLED_BACK"
                                        ? "bg-amber-500/20 text-amber-400"
                                        : "bg-sky-500/20 text-sky-400"
                                    }`}
                                  >
                                    {act.status}
                                  </span>
                                  <span className="text-[10px] text-slate-400">{act.sourceModule}</span>
                                </div>
                                <p className="text-xs font-semibold text-slate-100 mt-1.5">{act.title}</p>
                                <p className="text-[11px] font-mono text-slate-400 truncate">{act.filePath}</p>
                                {act.secretWarning && (
                                  <p className="text-[10px] text-rose-400 mt-1 flex items-center gap-1">
                                    <AlertTriangle className="w-3 h-3 shrink-0" /> Secret Leak Detected
                                  </p>
                                )}
                              </div>
                            ))}
                          </div>
                        )}
                      </div>

                      <form onSubmit={submitActionProposal} className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
                        <h3 className="text-sm font-semibold flex items-center gap-2">
                          <Send className="w-4 h-4 text-sky-400" /> Propose File / Config Change
                        </h3>
                        <input
                          type="text"
                          required
                          placeholder="Change Title (e.g., Fix NullPointerException in OrderService)"
                          value={actionForm.title}
                          onChange={(e) => setActionForm({ ...actionForm, title: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                        />
                        <input
                          type="text"
                          required
                          placeholder="Target Workspace Path (blocks '..' and '.git')"
                          value={actionForm.filePath}
                          onChange={(e) => setActionForm({ ...actionForm, filePath: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono"
                        />
                        <textarea
                          rows={2}
                          placeholder="Before content..."
                          value={actionForm.beforeContent}
                          onChange={(e) => setActionForm({ ...actionForm, beforeContent: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2.5 text-xs font-mono"
                        />
                        <textarea
                          rows={3}
                          required
                          placeholder="Proposed after content (scanned for API keys/secrets)..."
                          value={actionForm.afterContent}
                          onChange={(e) => setActionForm({ ...actionForm, afterContent: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2.5 text-xs font-mono"
                        />
                        <button className="w-full bg-sky-500 hover:bg-sky-600 text-slate-950 font-semibold py-2 rounded-lg text-xs">
                          Queue for Fail-Closed Review
                        </button>
                      </form>
                    </div>

                    <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl p-6">
                      <h3 className="text-sm font-semibold mb-4 flex items-center gap-2">
                        <Eye className="w-4 h-4 text-sky-400" /> Explicit Diff Inspection & Rollback Controls
                      </h3>

                      {!selectedAction ? (
                        <div className="h-80 flex flex-col items-center justify-center text-center text-slate-500">
                          <FileDiff className="w-10 h-10 mb-2 opacity-40" />
                          <p className="text-xs max-w-xs">
                            Select an action from the queue on the left to inspect its Before/After diff and secret scan results.
                          </p>
                        </div>
                      ) : (
                        <div className="space-y-4">
                          <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-slate-800">
                            <div>
                              <h4 className="text-sm font-bold text-slate-100">{selectedAction.title}</h4>
                              <code className="text-xs text-sky-400">{selectedAction.filePath}</code>
                            </div>
                            <span className="text-xs px-2.5 py-1 rounded bg-slate-800 font-semibold">
                              Status: {selectedAction.status}
                            </span>
                          </div>

                          {selectedAction.secretWarning && (
                            <div className="p-3.5 bg-rose-500/10 border border-rose-500/40 rounded-lg flex items-start gap-2.5">
                              <AlertTriangle className="w-5 h-5 text-rose-400 shrink-0 mt-0.5" />
                              <div>
                                <p className="text-xs font-bold text-rose-300">
                                  Security Alert: Potential Secret / API Key Leak Detected!
                                </p>
                                <p className="text-xs text-rose-200/80 mt-0.5">{selectedAction.secretWarning}</p>
                              </div>
                            </div>
                          )}

                          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                            <div>
                              <span className="text-[10px] uppercase tracking-wider text-rose-400 font-bold">
                                - Before (Current Snapshot)
                              </span>
                              <pre className="mt-1.5 p-3 bg-rose-950/20 border border-rose-500/20 rounded-lg text-xs font-mono text-rose-200 overflow-x-auto whitespace-pre-wrap min-h-[140px]">
                                {selectedAction.beforeContent}
                              </pre>
                            </div>
                            <div>
                              <span className="text-[10px] uppercase tracking-wider text-emerald-400 font-bold">
                                + After (Proposed Change)
                              </span>
                              <pre className="mt-1.5 p-3 bg-emerald-950/20 border border-emerald-500/20 rounded-lg text-xs font-mono text-emerald-200 overflow-x-auto whitespace-pre-wrap min-h-[140px]">
                                {selectedAction.afterContent}
                              </pre>
                            </div>
                          </div>

                          <p className="text-xs text-slate-400">Review only: apply or restore snapshots manually in your repository.</p>
                          <div className="flex flex-wrap gap-3 pt-2">
                            {selectedAction.status === "PENDING" && (
                              <>
                                <button
                                  onClick={() => handleActionDecision(selectedAction.id, "approve")}
                                  className="bg-emerald-500 hover:bg-emerald-600 text-slate-950 font-semibold px-4 py-2 rounded-lg text-xs flex items-center gap-1.5"
                                >
                                  <CheckCircle2 className="w-4 h-4" /> Approve Proposal
                                </button>
                                <button
                                  onClick={() => handleActionDecision(selectedAction.id, "reject")}
                                  className="bg-rose-500/15 hover:bg-rose-500/25 border border-rose-500/30 text-rose-300 font-semibold px-4 py-2 rounded-lg text-xs"
                                >
                                  Reject Change
                                </button>
                              </>
                            )}
                            {selectedAction.status === "APPROVED" && (
                              <button
                                onClick={() => handleActionDecision(selectedAction.id, "rollback")}
                                className="bg-amber-500 hover:bg-amber-600 text-slate-950 font-semibold px-4 py-2 rounded-lg text-xs flex items-center gap-1.5"
                              >
                                <RotateCcw className="w-4 h-4" /> Mark Rolled Back
                              </button>
                            )}
                          </div>
                        </div>
                      )}
                    </div>
                  </div>
                )}

                {/* SUB-TAB 3B: INCIDENT MEMORY & SECOND BRAIN */}
                {guardianSubTab === "memory" && (
                  <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                    <form onSubmit={createMemoryNote} className="lg:col-span-5 bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3 h-fit">
                      <h3 className="text-sm font-semibold flex items-center gap-2">
                        <Brain className="w-4 h-4 text-sky-400" /> Add Incident Memory / Decision Log
                      </h3>
                      <p className="text-[11px] text-slate-400">
                        Stored memories automatically enrich PulseGate Doctor AI diagnoses and scan for leaked secrets.
                      </p>
                      <input
                        type="text"
                        required
                        placeholder="Memory Title (e.g., Redis Connection Pool Tuning)"
                        value={memoryForm.title}
                        onChange={(e) => setMemoryForm({ ...memoryForm, title: e.target.value })}
                        className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                      />
                      <div className="grid grid-cols-2 gap-2">
                        <select
                          value={memoryForm.category}
                          onChange={(e) => setMemoryForm({ ...memoryForm, category: e.target.value })}
                          className="bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                        >
                          <option value="INCIDENT_POSTMORTEM">Incident Postmortem</option>
                          <option value="DECISION_LOG">Architecture Decision</option>
                          <option value="RUNBOOK">Recovery Runbook</option>
                        </select>
                        <input
                          type="number"
                          placeholder="Auto-Expiry (mins, opt)"
                          value={memoryForm.expiryMinutes}
                          onChange={(e) => setMemoryForm({ ...memoryForm, expiryMinutes: e.target.value })}
                          className="bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                        />
                      </div>
                      <input
                        type="text"
                        placeholder="Tags (e.g., redis, latency, checkout)"
                        value={memoryForm.tags}
                        onChange={(e) => setMemoryForm({ ...memoryForm, tags: e.target.value })}
                        className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                      />
                      <textarea
                        rows={4}
                        required
                        placeholder="Document root cause, fix notes, or handover instructions..."
                        value={memoryForm.content}
                        onChange={(e) => setMemoryForm({ ...memoryForm, content: e.target.value })}
                        className="w-full bg-slate-950 border border-slate-800 rounded-lg p-3 text-xs"
                      />
                      <button className="w-full bg-sky-500 hover:bg-sky-600 text-slate-950 font-semibold py-2 rounded-lg text-xs">
                        Save to Project Memory
                      </button>
                    </form>

                    <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
                      <div className="flex items-center justify-between gap-3">
                        <h3 className="text-sm font-semibold">Second Brain Knowledge Search</h3>
                        <input
                          type="text"
                          placeholder="Search memories, tags, fixes..."
                          value={brainQuery}
                          onChange={(e) => setBrainQuery(e.target.value)}
                          className="w-64 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs focus:outline-none focus:border-sky-500"
                        />
                      </div>

                      {filteredMemories.length === 0 ? (
                        <p className="text-xs text-slate-500 py-8 text-center">No matching incident memories found.</p>
                      ) : (
                        <div className="space-y-3 max-h-[420px] overflow-y-auto pr-1">
                          {filteredMemories.map((mem) => (
                            <div key={mem.id} className="p-4 bg-slate-950 border border-slate-800 rounded-lg">
                              <div className="flex items-center justify-between gap-2">
                                <div className="flex items-center gap-2">
                                  <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-sky-500/15 text-sky-300">
                                    {mem.category}
                                  </span>
                                  {mem.secretDetected && (
                                    <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-rose-500/20 text-rose-400">
                                      Secret Warning
                                    </span>
                                  )}
                                  {mem.tags && <span className="text-[11px] text-slate-400">#{mem.tags}</span>}
                                </div>
                                <button
                                  onClick={() => deleteMemoryNote(mem.id)}
                                  className="text-slate-500 hover:text-rose-400 p-1"
                                  title="Delete Memory"
                                >
                                  <Trash2 className="w-3.5 h-3.5" />
                                </button>
                              </div>
                              <h4 className="text-xs font-bold text-slate-100 mt-2">{mem.title}</h4>
                              <p className="text-xs text-slate-300 mt-1.5 whitespace-pre-wrap leading-relaxed">
                                {mem.content}
                              </p>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>
                )}

                {/* SUB-TAB 3C: GITHUB REPO INSPECTOR */}
                {guardianSubTab === "github" && (
                  <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 max-w-2xl space-y-4">
                    <h3 className="text-sm font-semibold flex items-center gap-2">
                      <GitBranch className="w-4 h-4 text-sky-400" /> GitHub Repository Metadata Inspector
                    </h3>
                    <p className="text-xs text-slate-400">
                      Inspect any public GitHub repository's default branch, open issues, and latest activity before linking fixes.
                    </p>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        placeholder="owner/repo (e.g., spring-projects/spring-boot)"
                        value={ghRepo}
                        onChange={(e) => setGhRepo(e.target.value)}
                        className="flex-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono"
                      />
                      <button
                        onClick={inspectGitHubRepo}
                        className="bg-sky-500 hover:bg-sky-600 text-slate-950 font-semibold px-4 py-2 rounded-lg text-xs"
                      >
                        Inspect Repo
                      </button>
                    </div>
                    {ghInfo && (
                      <pre className="p-4 bg-slate-950 border border-slate-800 rounded-lg text-xs font-mono text-sky-300 overflow-x-auto">
                        {JSON.stringify(ghInfo, null, 2)}
                      </pre>
                    )}
                  </div>
                )}
              </div>
            )}

            {/* ============================================================ */}
            {/* OPTION 4: PULSEGATE POLISH (UNSLOP 9-PASS UI AUDITOR STUDIO)  */}
            {/* ============================================================ */}
            {activeTab === "polish" && (
              <div className="space-y-6">
                {/* Top Summary KPI Strip */}
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Latest UI Craft Score</p>
                    <p
                      className={`text-3xl font-bold mt-1 tabular-nums ${
                        (activeAudit?.craftScore ?? polishData.avgCraftScore) >= 80
                          ? "text-emerald-400"
                          : (activeAudit?.craftScore ?? polishData.avgCraftScore) >= 55
                          ? "text-amber-400"
                          : "text-rose-400"
                      }`}
                    >
                      {activeAudit ? activeAudit.craftScore : polishData.avgCraftScore} / 100
                    </p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl">
                    <p className="text-xs text-slate-400">Audit Methodology</p>
                    <p className="text-sm font-semibold text-teal-300 mt-1.5">
                      9-Pass Redline Review (Unslop Engine)
                    </p>
                    <p className="text-[11px] text-slate-400 mt-0.5">
                      Spacing · Color · Icons · Copy · Type · Layout
                    </p>
                  </div>
                  <div className="bg-slate-900 border border-slate-800 p-5 rounded-xl flex items-center justify-between">
                    <div>
                      <p className="text-xs text-slate-400">Screens Audited</p>
                      <p className="text-2xl font-bold mt-1 tabular-nums">{polishData.reports.length}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        setPolishForm({
                          screenName: "Vibecoded Hero Card",
                          sourceType: "CODE",
                          codeOrUrl: SAMPLE_SLOP_UI
                        })
                      }
                      className="text-xs bg-slate-800 hover:bg-slate-700 text-teal-300 px-3 py-2 rounded-lg"
                    >
                      Load Slop Sample
                    </button>
                  </div>
                </div>

                {/* Main Split Studio */}
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                  {/* Left 5 Cols: UI Input & Slop Audit Findings */}
                  <div className="lg:col-span-5 space-y-6">
                    <form onSubmit={runPolishAudit} className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
                      <h3 className="text-sm font-semibold flex items-center gap-2">
                        <Paintbrush className="w-4 h-4 text-teal-300" /> Audit Frontend Code or Live URL
                      </h3>

                      <div className="grid grid-cols-2 gap-2">
                        <input
                          type="text"
                          required
                          placeholder="Component / Screen Name"
                          value={polishForm.screenName}
                          onChange={(e) => setPolishForm({ ...polishForm, screenName: e.target.value })}
                          className="bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                        />
                        <select
                          value={polishForm.sourceType}
                          onChange={(e) => setPolishForm({ ...polishForm, sourceType: e.target.value })}
                          className="bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs"
                        >
                          <option value="CODE">React / Tailwind / HTML Code</option>
                          <option value="URL">Live Website URL</option>
                        </select>
                      </div>

                      {polishForm.sourceType === "URL" ? (
                        <input
                          type="url"
                          required
                          placeholder="https://example.com"
                          value={polishForm.codeOrUrl}
                          onChange={(e) => setPolishForm({ ...polishForm, codeOrUrl: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono"
                        />
                      ) : (
                        <textarea
                          rows={7}
                          required
                          placeholder="Paste React JSX, Tailwind HTML, or CSS snippet..."
                          value={polishForm.codeOrUrl}
                          onChange={(e) => setPolishForm({ ...polishForm, codeOrUrl: e.target.value })}
                          className="w-full bg-slate-950 border border-slate-800 rounded-lg p-3 text-xs font-mono focus:outline-none focus:border-teal-500"
                        />
                      )}

                      <button
                        type="submit"
                        disabled={auditingUi}
                        className="w-full bg-teal-400 hover:bg-teal-300 text-slate-950 font-semibold py-2.5 rounded-lg text-xs flex items-center justify-center gap-1.5"
                      >
                        <Sparkles className="w-3.5 h-3.5" />
                        {auditingUi ? "Running 9-Pass UI Audit..." : "Run Slop Audit & 9-Pass Redesign"}
                      </button>
                    </form>

                    {/* Detected Slop Signs Card */}
                    {activeAudit && (
                      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
                        <h4 className="text-xs font-bold uppercase tracking-wider text-amber-400">
                          Detected AI Slop Signs
                        </h4>
                        <div className="space-y-2">
                          {activeAudit.slopFindings.split("\n").map((item, idx) => (
                            <div key={idx} className="p-2.5 bg-slate-950 border border-slate-800 rounded-lg text-xs text-slate-300">
                              {item}
                            </div>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Right 7 Cols: Design Direction + Live Visual / Code Before & After */}
                  <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl p-6 space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h3 className="text-sm font-semibold flex items-center gap-2">
                        <Layout className="w-4 h-4 text-teal-300" /> Unslopped Before vs. After Studio
                      </h3>
                      <div className="flex gap-1.5 text-xs">
                        <button
                          onClick={() => setPolishViewMode("preview")}
                          className={`px-3 py-1 rounded flex items-center gap-1 ${
                            polishViewMode === "preview" ? "bg-teal-400 text-slate-950 font-semibold" : "bg-slate-800 text-slate-300"
                          }`}
                        >
                          <Globe className="w-3 h-3" /> Live Visual Preview
                        </button>
                        <button
                          onClick={() => setPolishViewMode("code")}
                          className={`px-3 py-1 rounded flex items-center gap-1 ${
                            polishViewMode === "code" ? "bg-teal-400 text-slate-950 font-semibold" : "bg-slate-800 text-slate-300"
                          }`}
                        >
                          <Code2 className="w-3 h-3" /> Clean Code Diff
                        </button>
                      </div>
                    </div>

                    {!activeAudit ? (
                      <div className="h-80 flex flex-col items-center justify-center text-center text-slate-500">
                        <Paintbrush className="w-10 h-10 mb-2 opacity-40" />
                        <p className="text-xs max-w-xs">
                          Paste any AI-generated Tailwind/HTML component on the left and click "Run Slop Audit" to transform it into a clean, deliberate interface.
                        </p>
                      </div>
                    ) : (
                      <>
                        <div className="p-3.5 bg-slate-950 border border-slate-800 rounded-lg">
                          <span className="text-[10px] uppercase tracking-wider text-teal-300 font-semibold">
                            Product Design Direction
                          </span>
                          <p className="text-xs text-slate-300 mt-1">{activeAudit.designDirection}</p>
                        </div>

                        {polishViewMode === "preview" ? (
                          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                            <div>
                              <span className="text-[10px] uppercase tracking-wider text-rose-400 font-bold">
                                Before (AI Slop — Score {activeAudit.craftScore}/100)
                              </span>
                              <iframe
                                title="Before HTML Preview"
                                sandbox=""
                                srcDoc={buildPreviewHtml(activeAudit.originalCode)}
                                className="w-full h-64 mt-1.5 rounded-lg border border-slate-800 bg-slate-950"
                              />
                            </div>
                            <div>
                              <span className="text-[10px] uppercase tracking-wider text-emerald-400 font-bold">
                                After (9-Pass Crafted UI)
                              </span>
                              <iframe
                                title="After HTML Preview"
                                sandbox=""
                                srcDoc={buildPreviewHtml(activeAudit.polishedCode)}
                                className="w-full h-64 mt-1.5 rounded-lg border border-slate-800 bg-slate-950"
                              />
                            </div>
                          </div>
                        ) : (
                          <div>
                            <div className="flex items-center justify-between mb-1.5">
                              <span className="text-[10px] uppercase tracking-wider text-emerald-400 font-semibold">
                                Polished Production Code
                              </span>
                              <button
                                onClick={() => {
                                  navigator.clipboard.writeText(activeAudit.polishedCode);
                                  setCopiedPolished(true);
                                  setTimeout(() => setCopiedPolished(false), 2000);
                                }}
                                className="text-[11px] flex items-center gap-1 text-slate-400 hover:text-white"
                              >
                                {copiedPolished ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                                {copiedPolished ? "Copied" : "Copy Clean Code"}
                              </button>
                            </div>
                            <pre className="p-3.5 bg-slate-950 border border-slate-800 rounded-lg text-xs font-mono text-emerald-300 overflow-x-auto whitespace-pre-wrap max-h-64">
                              {activeAudit.polishedCode}
                            </pre>
                          </div>
                        )}

                        {/* Bridge Polish -> Guardian */}
                        <div className="pt-2 flex justify-end">
                          <button
                            onClick={() => sendUiPatchToGuardian(activeAudit)}
                            className="bg-sky-500/15 hover:bg-sky-500/25 border border-sky-500/30 text-sky-300 font-semibold py-2 px-4 rounded-lg text-xs flex items-center gap-1.5"
                          >
                            <ShieldCheck className="w-3.5 h-3.5" /> Send UI Patch to Guardian for Approval
                          </button>
                        </div>
                      </>
                    )}
                  </div>
                </div>
              </div>
            )}

            {/* ============================================================ */}
            {/* LIVE TRAFFIC, BUG, GUARDIAN & UI SIMULATOR (ALL 4 MODULES)   */}
            {/* ============================================================ */}
            {activeTab === "simulator" && (
              <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 max-w-4xl">
                <h2 className="text-lg font-bold mb-1">PulseGate All-in-One Live Simulator</h2>
                <p className="text-xs text-slate-400 mb-6">
                  Trigger real-world scenarios in one click to test Shield, Doctor, Guardian, and Polish end-to-end.
                </p>

                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("normal")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-emerald-500 rounded-xl text-left transition"
                  >
                    <Play className="w-5 h-5 text-emerald-400 mb-2" />
                    <p className="text-sm font-semibold">1. Normal Healthy Traffic (Shield)</p>
                    <p className="text-xs text-slate-400 mt-1">Sends 5 valid requests through the reverse proxy.</p>
                  </button>

                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("ddos")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-rose-500 rounded-xl text-left transition"
                  >
                    <Zap className="w-5 h-5 text-rose-400 mb-2" />
                    <p className="text-sm font-semibold">2. DDoS / Bot Traffic Spike (Shield)</p>
                    <p className="text-xs text-slate-400 mt-1">Fires 70 rapid requests to trigger HTTP 429 rate-limiting.</p>
                  </button>

                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("crash")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-amber-500 rounded-xl text-left transition"
                  >
                    <AlertTriangle className="w-5 h-5 text-amber-400 mb-2" />
                    <p className="text-sm font-semibold">3. Upstream Crash 500 (Shield + Doctor)</p>
                    <p className="text-xs text-slate-400 mt-1">Trips Circuit Breaker OPEN & raises Critical Doctor Alert.</p>
                  </button>

                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("latency")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-indigo-500 rounded-xl text-left transition"
                  >
                    <Activity className="w-5 h-5 text-indigo-400 mb-2" />
                    <p className="text-sm font-semibold">4. Pre-Crash Latency Spike (Doctor)</p>
                    <p className="text-xs text-slate-400 mt-1">Injects 1.6s slow responses to trigger Predictive Warning.</p>
                  </button>

                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("guardian")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-sky-500 rounded-xl text-left transition"
                  >
                    <ShieldCheck className="w-5 h-5 text-sky-400 mb-2" />
                    <p className="text-sm font-semibold">5. AI Agent Leaked Secret Patch (Guardian)</p>
                    <p className="text-xs text-slate-400 mt-1">
                      Queues a code patch with a hardcoded Stripe key into Guardian for Diff Review & Secret Alert.
                    </p>
                  </button>

                  <button
                    disabled={simLoading}
                    onClick={() => runSimulation("polish")}
                    className="p-4 bg-slate-950 border border-slate-800 hover:border-teal-400 rounded-xl text-left transition"
                  >
                    <Paintbrush className="w-5 h-5 text-teal-300 mb-2" />
                    <p className="text-sm font-semibold">6. Vibecoded Slop UI Audit (Polish)</p>
                    <p className="text-xs text-slate-400 mt-1">
                      Audits a purple-gradient emoji-heavy card and generates a clean 9-pass visual redesign.
                    </p>
                  </button>
                </div>

                {simStatus && (
                  <div className="mt-5 p-3.5 bg-indigo-500/10 border border-indigo-500/30 rounded-lg text-xs text-indigo-300">
                    {simStatus}
                  </div>
                )}
              </div>
            )}
          </>
        )}
      </main>

      {/* Add Website Modal */}
      {showNewModal && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center p-4 z-50">
          <form onSubmit={createProject} className="bg-slate-900 border border-slate-800 rounded-xl p-6 w-full max-w-md space-y-4 max-h-[90vh] overflow-y-auto">
            <h3 className="text-lg font-bold">Register Website / Backend API</h3>
            <div>
              <label className="text-xs text-slate-400">Project Name</label>
              <input
                type="text"
                placeholder="e.g., CampusDesk Production API"
                required
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-sm"
                onChange={(e) => setNewProject({ ...newProject, name: e.target.value })}
              />
            </div>
            <div>
              <label className="text-xs text-slate-400">Target Website / API Base URL</label>
              <input
                type="url"
                value={newProject.targetUrl}
                required
                placeholder="https://your-backend-api.com"
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-sm"
                onChange={(e) => setNewProject({ ...newProject, targetUrl: e.target.value })}
              />
            </div>
            <div className="bg-slate-950 border border-slate-800 rounded-lg p-3 text-xs text-slate-400"><p className="font-semibold text-slate-200 mb-1">Automatic website monitoring included</p>Public HTTPS health checks start automatically after registration. Gateway forwarding requires a separately approved host and proxy integration. Only register sites you are authorized to monitor.</div>
            <FixModeFields value={newProject} onChange={setNewProject}/>
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setShowNewModal(false)} className="px-4 py-2 text-xs text-slate-400">
                Cancel
              </button>
              <button type="submit" className="px-4 py-2 bg-emerald-500 text-slate-950 font-semibold rounded-lg text-xs">
                Register & Start Monitoring
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
