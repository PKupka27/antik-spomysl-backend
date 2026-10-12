package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class PFLAsyncConfig {

    /**
     * Dedicated thread pool for pofil mail sending.
     * 2 core threads, queue capacity 100 — emails are low-priority and can wait.
     * CallerRunsPolicy as rejection handler keeps things simple: if the queue fills up
     * (unlikely), the caller thread sends the email synchronously.
     */
    @Bean("pflMailExecutor")
    public Executor pflMailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("pfl-mail-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
