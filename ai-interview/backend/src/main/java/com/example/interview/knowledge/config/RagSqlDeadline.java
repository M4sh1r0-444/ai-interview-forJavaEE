package com.example.interview.knowledge.config;

import com.example.interview.knowledge.model.Deadline;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.session.ResultHandler;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.Statement;
import java.util.function.Supplier;

/**
 * 同步 SQL：服务端 MAX_EXECUTION_TIME + 驱动 networkTimeout，退出时还原连接。
 * 不启动 Future、不遗留后台查询；为 Hikari 获取连接预留 500ms（application.yml）。
 */
@Component
@Intercepts(@Signature(type = StatementHandler.class, method = "query", args = {Statement.class, ResultHandler.class}))
public class RagSqlDeadline implements Interceptor {
    private static final ThreadLocal<Deadline> CURRENT = new ThreadLocal<>();
    public static final int CONNECTION_WAIT_MS = 500;

    public static int timeoutMs(Deadline deadline) {
        long remaining = deadline.remainingMs() - CONNECTION_WAIT_MS;
        if (remaining <= 0) throw new Exhausted();
        // Connector/J 在 TLS 读超时后的 close_notify 可能再消耗一个 socket timeout。
        // 服务端执行与驱动读各自只取剩余预算的一半，给关闭连接留出时间。
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1, remaining / 2));
    }

    public static <T> T call(Deadline deadline, Supplier<T> action) {
        timeoutMs(deadline);
        Deadline previous = CURRENT.get();
        CURRENT.set(deadline);
        try { return action.get(); }
        finally { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        Deadline deadline = CURRENT.get();
        if (deadline == null) return invocation.proceed();
        long millis = deadline.remainingMs();
        if (millis <= 0) throw new Exhausted();
        Connection connection = ((Statement) invocation.getArgs()[0]).getConnection();
        int previous = connection.getNetworkTimeout();
        int bounded = (int) Math.min(Integer.MAX_VALUE, Math.max(1, millis / 2));
        connection.setNetworkTimeout(Runnable::run, previous > 0 ? Math.min(previous, bounded) : bounded);
        try { return invocation.proceed(); }
        finally { if (!connection.isClosed()) connection.setNetworkTimeout(Runnable::run, previous); }
    }

    public static class Exhausted extends RuntimeException { }
}
