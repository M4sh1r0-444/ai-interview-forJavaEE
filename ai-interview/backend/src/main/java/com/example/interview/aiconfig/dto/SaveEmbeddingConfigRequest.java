package com.example.interview.aiconfig.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class SaveEmbeddingConfigRequest extends SaveAiConfigRequest {
    @NotNull(message = "向量维度不能为空")
    @Min(value = 1, message = "向量维度至少为 1")
    @Max(value = 8192, message = "向量维度不能超过 8192")
    private Integer dimensions;
}
