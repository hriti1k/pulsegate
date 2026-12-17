package com.pulsegate.config;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
@Configuration
public class WebsiteMonitorConfig {
 @Bean(name="websiteMonitorScheduler") public ThreadPoolTaskScheduler websiteMonitorScheduler(){var scheduler=new ThreadPoolTaskScheduler();scheduler.setPoolSize(1);scheduler.setThreadNamePrefix("health-scheduler-");return scheduler;}
 // Existing anomaly and healing schedules keep their own scheduler.
 @Bean(name="taskScheduler") @Primary public ThreadPoolTaskScheduler taskScheduler(){var scheduler=new ThreadPoolTaskScheduler();scheduler.setPoolSize(1);scheduler.setThreadNamePrefix("pulsegate-scheduler-");return scheduler;}
}
