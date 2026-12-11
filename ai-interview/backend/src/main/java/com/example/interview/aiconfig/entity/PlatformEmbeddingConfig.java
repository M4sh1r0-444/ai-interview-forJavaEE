package com.example.interview.aiconfig.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.ToString;

@Data
@TableName("platform_embedding_config")
public class PlatformEmbeddingConfig {
    @TableId
    private Long id;
    private String apiUrl;
    @ToString.Exclude
    private String apiKeyCipher;
    private String model;
    private Integer dimensions;
}
