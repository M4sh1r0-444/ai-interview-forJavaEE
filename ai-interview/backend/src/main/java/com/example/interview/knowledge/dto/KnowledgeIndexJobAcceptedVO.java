package com.example.interview.knowledge.dto;

import com.example.interview.knowledge.entity.KnowledgeIndexJob;

public record KnowledgeIndexJobAcceptedVO(long jobId, String jobType, String status,
                                          String targetCollection, String indexVersion) {
    public static KnowledgeIndexJobAcceptedVO of(KnowledgeIndexJob job) {
        return new KnowledgeIndexJobAcceptedVO(job.getId(), job.getJobType(), job.getStatus(),
                job.getTargetCollection(), job.getIndexVersion());
    }
}
