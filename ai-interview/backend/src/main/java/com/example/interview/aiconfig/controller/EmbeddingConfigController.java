package com.example.interview.aiconfig.controller;

import com.example.interview.aiconfig.dto.*;
import com.example.interview.aiconfig.service.EmbeddingConfigService;
import com.example.interview.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/ai-config/embedding")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class EmbeddingConfigController {
    private final EmbeddingConfigService service;

    @GetMapping
    public Result<EmbeddingConfigVO> get() { return Result.ok(service.get()); }

    @PutMapping
    public Result<EmbeddingConfigVO> save(@Valid @RequestBody SaveEmbeddingConfigRequest request) {
        return Result.ok(service.save(request));
    }

    @PostMapping("/test")
    public Result<AiConfigTestVO> test(@Valid @RequestBody SaveEmbeddingConfigRequest request) {
        return Result.ok(service.test(request));
    }

    @DeleteMapping
    public Result<Map<String, Boolean>> delete() {
        service.delete();
        return Result.ok(Map.of("deleted", true));
    }
}
