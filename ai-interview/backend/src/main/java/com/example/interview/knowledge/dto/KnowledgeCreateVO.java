package com.example.interview.knowledge.dto;

import com.example.interview.knowledge.entity.KnowledgeChunk;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class KnowledgeCreateVO extends KnowledgeChunk {
    private String indexStatus;
    private Long indexJobId;
}
