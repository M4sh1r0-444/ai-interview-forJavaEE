package com.example.interview.knowledge.vector;

import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.PointMeta;
import com.example.interview.knowledge.model.VectorPoint;
import com.example.interview.knowledge.model.VectorSearchHit;

import java.util.List;

/**
 * 向量库适配（公共契约 §6）：显式物理 collection 的初始化、写入、按源版本删除、计数、
 * 查询、别名解析与原子切换。
 *
 * <p>在线查询接受 alias；后台写入只接受物理 collection，任务执行时不得重新解析 alias。
 * 所有查询都必须带岗位、启用状态与 fingerprint 过滤；缺少岗位参数时返回空，禁止无过滤查询。
 * 每个方法的时间上限取「自身默认超时」与「剩余预算」的较小值，热路径不重试外部服务。</p>
 */
public interface VectorStore {

    /**
     * 创建或校验物理 collection：不存在则创建（size = 模型维度、Cosine）并建立 payload 索引；
     * 已存在则校验维度、距离以及既有 point 的 fingerprint，不兼容时抛出异常，绝不自动删除再建。
     */
    IndexManifest ensureCollection(String collection, int dimensions, String indexVersion,
                                   String embeddingFingerprint, Deadline deadline);

    /** 读取 collection 配置；不存在抛 NOT_FOUND。 */
    IndexManifest describeCollection(String collection, Deadline deadline);

    /** 分批 upsert（wait=true），只有全部批次确认 completed 才返回；收到 acknowledged 不算完成。 */
    void upsertPoints(String collection, List<VectorPoint> points, Deadline deadline);

    /**
     * 删除某来源的旧 point：版本低于 keepVersion，或版本相同但 hash 与 keepHash 不同。
     * 不按来源整体删除；更高版本（例如并发任务写入的）一律保留。
     */
    void deleteStaleVersions(String collection, long chunkId, long keepVersion, String keepHash, Deadline deadline);

    /** 删除某来源的全部 point（仅用于来源下线 / 删除的 DELETE 任务）。 */
    void deleteSource(String collection, long chunkId, Deadline deadline);

    /** Version-bounded deletion: never removes a newer re-enabled source. */
    default void deleteSourceThroughVersion(String collection, long chunkId, long version, String hash, Deadline deadline) {
        throw new UnsupportedOperationException("Version-bounded deletion unsupported");
    }

    /** Deletes explicitly reconciled UUIDs only; never a whole source filter. */
    default void deletePointIds(String collection, List<java.util.UUID> ids, Deadline deadline) {
        throw new UnsupportedOperationException("Point deletion unsupported");
    }

    /** 精确 point 数。 */
    long count(String collection, Deadline deadline);

    /** 带 position / status / fingerprint 过滤的 Query API；positionId 为空返回空列表。 */
    List<VectorSearchHit> query(String collectionOrAlias, float[] queryVector, int limit,
                                Long positionId, String embeddingFingerprint, Double minScore,
                                Deadline deadline);

    /** 分页 scroll 全量 point 元数据（不含向量），用于对账。 */
    List<PointMeta> scrollAll(String collection, Deadline deadline);

    /** 解析 alias 指向的物理 collection；alias 不存在返回 null。 */
    String resolveAlias(String alias, Deadline deadline);

    /** 原子切换：先把 alias 从所有 collection 解绑，再指向目标（Qdrant 单次事务完成）。 */
    void switchAlias(String alias, String targetCollection, Deadline deadline);

    /** 仅用于隔离测试与 CLI 清理：删除物理 collection。alias 名称不生效。 */
    void deleteCollection(String collection, Deadline deadline);
}
