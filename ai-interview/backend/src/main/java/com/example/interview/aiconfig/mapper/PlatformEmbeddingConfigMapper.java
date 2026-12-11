package com.example.interview.aiconfig.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.interview.aiconfig.entity.PlatformEmbeddingConfig;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface PlatformEmbeddingConfigMapper extends BaseMapper<PlatformEmbeddingConfig> {
    @Select("SELECT * FROM platform_embedding_config WHERE id = 1 FOR UPDATE")
    PlatformEmbeddingConfig lockConfig();

    @Update("UPDATE platform_embedding_config SET api_url = NULL, api_key_cipher = NULL, model = NULL, dimensions = NULL WHERE id = 1")
    void clearConfig();
}
