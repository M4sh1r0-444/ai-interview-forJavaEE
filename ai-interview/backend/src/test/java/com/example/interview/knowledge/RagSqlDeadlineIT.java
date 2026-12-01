package com.example.interview.knowledge;

import com.example.interview.knowledge.config.RagSqlDeadline;
import com.example.interview.knowledge.mapper.OnlineKnowledgeSql;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.KnowledgeSearchService;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.annotations.*;
import org.mybatis.spring.SqlSessionTemplate;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class RagSqlDeadlineIT {
    @Autowired SqlSessionTemplate session;
    @Autowired HikariDataSource pool;
    @Autowired KnowledgeSearchService search;
    public interface Probe {
        @SelectProvider(type=ProbeSql.class,method="slow") long slow(@Param("timeoutMs") int timeoutMs);
        @Select("SELECT SLEEP(2)") int sleep();
        @Select("SELECT 1") int healthy();
    }
    public static class ProbeSql {
        public static String slow(Map<String,Object> params) {
            return OnlineKnowledgeSql.hint(params)+"COUNT(*) FROM knowledge_chunk a CROSS JOIN knowledge_chunk b "
                    +"CROSS JOIN knowledge_chunk c CROSS JOIN knowledge_chunk d "
                    +"WHERE CONCAT(a.content,b.content,c.content,d.content) LIKE '%p2-no-match-timer-probe%'";
        }
    }
    Probe probe;
    @BeforeEach void register() {
        if(!session.getConfiguration().hasMapper(Probe.class)) session.getConfiguration().addMapper(Probe.class);
        probe=session.getMapper(Probe.class);
    }
    @Test void mysqlExecutionLimitReallyTerminatesSqlAndReturnsConnection() {
        long start=System.nanoTime();
        Throwable error=catchThrowable(() -> RagSqlDeadline.call(Deadline.after(2000),()->probe.slow(50)));
        SQLException sql=null;
        for(Throwable cause=error;cause!=null;cause=cause.getCause()) if(cause instanceof SQLException s) sql=s;
        assertThat((Object) sql).isNotNull();
        assertThat(sql.getErrorCode()).isEqualTo(3024);
        long elapsed=(System.nanoTime()-start)/1_000_000;
        assertThat(elapsed).isLessThan(1800);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(probe.healthy()).isEqualTo(1);
        System.out.println("P2 SQL server timeout errorCode=3024 elapsedMs="+elapsed+" activeConnections=0");
    }
    @Test void driverReadDeadlineClosesTimedOutConnection() {
        long start=System.nanoTime();
        assertThatThrownBy(()->RagSqlDeadline.call(Deadline.after(800),()->probe.sleep())).isInstanceOf(RuntimeException.class);
        long elapsed=(System.nanoTime()-start)/1_000_000;
        assertThat(elapsed).isLessThan(1500);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(probe.healthy()).isEqualTo(1);
        System.out.println("P2 JDBC network timeout elapsedMs="+elapsed+" activeConnections=0");
    }
    @Test void saturatedPoolIsBoundedAndRecovers() throws Exception {
        assertThat(pool.getConnectionTimeout()).isEqualTo(500);
        List<Connection> held=new ArrayList<>();
        try {
            for(int i=0;i<pool.getMaximumPoolSize();i++) held.add(pool.getConnection());
            var result=search.retrieve(new KnowledgeSearchRequest(1L,"Redis 缓存",null,"不会",List.of()));
            assertThat(result.fallbackReason()).isEqualTo(FallbackReason.FULLTEXT_ERROR);
            assertThat(result.elapsedMs()).isLessThan(1200);
            System.out.println("P2 saturated pool elapsedMs="+result.elapsedMs());
        } finally { for(Connection c:held) c.close(); }
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(search.search(1L,"+redis")).isNotEmpty();
    }
}
