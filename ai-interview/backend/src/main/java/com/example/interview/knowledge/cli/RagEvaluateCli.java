package com.example.interview.knowledge.cli;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.*;
import org.springframework.boot.SpringApplication;

import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Offline evaluation through the production Java components. No HTTP server or business schedulers. */
public final class RagEvaluateCli {
    public record Source(String title, String contentHash) { }
    public record Sample(String id, String groupId, String split, String category, Long positionId,
                         String questionText, String currentFollowup, String answerText,
                         List<Source> expectedSources, boolean expectedEmpty, String skillCode) { }
    public record Observation(Sample sample, List<Long> expected, List<Long> actual, List<Long> raw,
                              List<Long> validatedVector, String retrievalType, String fallbackReason,
                              double elapsedMs, Map<String, Double> timings, List<Map<String,Object>> candidates,
                              int violations) { }
    private static final Pattern MARKER = Pattern.compile("^\\[K:(\\d+):v");
    private RagEvaluateCli() { }

    public static void main(String[] args) {
        Map<String,String> options = new LinkedHashMap<>();
        List<String> spring = new ArrayList<>();
        int exit = 1;
        Map<String,Object> report = new LinkedHashMap<>();
        try {
            for (int i=0; i<args.length; i++) {
                if (args[i].equals("--help")) { System.out.println("rag_evaluate.sh --dataset <jsonl> --split dev|test --mode fulltext-legacy|fulltext-context|vector --report <json> [--warmup N] [--repetitions N] [--scenario cold|stable|fault|indexing] [--frozen-config <json>] [--protocol-only] [--spring.key=value]"); return; }
                if (!args[i].startsWith("--")) throw new IllegalArgumentException("INVALID_OPTION");
                if (args[i].contains("=")) { spring.add(args[i]); continue; }
                String key = args[i].substring(2);
                if (key.equals("protocol-only")) { options.put(key,"true"); continue; }
                if (!Set.of("dataset","split","mode","report","warmup","repetitions","scenario","frozen-config").contains(key)
                        || i+1>=args.length) throw new IllegalArgumentException("INVALID_OPTION");
                options.put(key,args[++i]);
            }
            for (String key : List.of("dataset","split","mode","report"))
                if (!options.containsKey(key)) throw new IllegalArgumentException("MISSING_"+key);
            String mode = options.get("mode"), split = options.get("split");
            if (!Set.of("fulltext-legacy","fulltext-context","vector").contains(mode)
                    || !Set.of("dev","test").contains(split)) throw new IllegalArgumentException("INVALID_MODE_OR_SPLIT");
            byte[] bytes = Files.readAllBytes(Path.of(options.get("dataset")));
            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            List<Sample> all = new ArrayList<>();
            for (String line : new String(bytes, java.nio.charset.StandardCharsets.UTF_8).lines().toList())
                if (!line.isBlank()) all.add(JsonUtils.mapper().readValue(line, Sample.class));
            validate(all);
            List<Sample> selected = all.stream().filter(s -> s.split().equals(split)).toList();
            int repetitions = Integer.parseInt(options.getOrDefault("repetitions","1"));
            int warmup = Integer.parseInt(options.getOrDefault("warmup","0"));
            if (repetitions < 1 || warmup < 0) throw new IllegalArgumentException("INVALID_SAMPLE_COUNT");
            String scenario = options.getOrDefault("scenario", "cold");
            if (!Set.of("cold","stable","fault","indexing").contains(scenario)) throw new IllegalArgumentException("INVALID_SCENARIO");
            if (scenario.equals("stable") && (selected.size()*repetitions<300 || warmup<1))
                throw new IllegalArgumentException("STABLE_REQUIRES_WARMUP_AND_300_REQUESTS");
            System.out.printf("samples=%d retrievals=%d warmup=%d embeddingRequestsUpperBound=%d (no index rebuild)%n",
                    selected.size(), selected.size()*repetitions, warmup, mode.equals("vector") ? selected.size()*repetitions+warmup : 0);
            report.put("runId", Instant.now().toString()); report.put("datasetSha256",sha);
            report.put("legacyBaseline", "pre-vector answer-only full-answer extraction; strict-2 AND then loose-4 OR; top5 source IDs (old formatter retained all five 200-char excerpts)");
            report.put("mode", mode); report.put("split", split); report.put("scenario", scenario);
            report.put("concurrency",1); report.put("warmup",warmup);
            report.put("semanticQualityVerified",false);
            SpringApplication app = new SpringApplication(RagEvaluationConfig.class);
            app.setDefaultProperties(Map.of("spring.main.web-application-type","none", "spring.main.banner-mode","off",
                    "rag.cli.enabled","true", "rag.evaluation.enabled","true", "mybatis-plus.global-config.banner","false",
                    "logging.level.com.example.interview","INFO", "logging.level.com.example.interview.knowledge.mapper","INFO"));
            spring.add("--rag.mode="+(mode.equals("vector")?"vector":"fulltext"));
            spring.add("--rag.index.worker-enabled=false");
            try (var context = app.run(spring.toArray(String[]::new))) {
                RagIndexCli.rejectMissingProfileConfig(context);
                var props = context.getBean(RagProperties.class);
                var embedding = com.example.interview.knowledge.embedding.ConfiguredEmbeddingProvider
                        .snapshot(context.getBean(EmbeddingProvider.class));
                var mapper = context.getBean(KnowledgeChunkMapper.class);
                var segmenter = context.getBean(KnowledgeSegmenter.class);
                var search = context.getBean(KnowledgeSearchService.class);
                var fulltext = context.getBean(FulltextKnowledgeRetriever.class);
                var formatter = context.getBean(KnowledgeContextFormatter.class);
                var sourceRows = mapper.selectList(new QueryWrapper<>());

                Map<String,Object> config = new LinkedHashMap<>();
                config.put("profile",embedding.profile().toSnapshot()); config.put("minScore",props.getMinScore());
                config.put("candidateLimit",props.getCandidateLimit()); config.put("topK",props.getTopK());
                config.put("contextMaxChars",props.getContextMaxChars()); config.put("perSourceMaxChars",props.getPerSourceMaxChars());
                config.put("readAlias",props.getQdrant().getReadAlias()); config.put("writeCollection",props.getQdrant().getWriteCollection());
                config.put("indexVersion",props.getIndex().getVersion()); config.put("datasetSha256",sha);
                report.put("config", config); report.put("sourceCount",sourceRows.size());
                report.put("queryConfigSha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(JsonUtils.toJson(config).getBytes(java.nio.charset.StandardCharsets.UTF_8))));
                try (var db = context.getBean(javax.sql.DataSource.class).getConnection()) { report.put("database",db.getCatalog()); }
                // Resolve every gold label before issuing any embedding requests.
                Map<String,List<Long>> gold = new HashMap<>();
                for (Sample sample : all) gold.put(sample.id(),resolve(sample, sourceRows, segmenter));
                boolean protocol = options.containsKey("protocol-only");
                report.put("protocolOnly",protocol);
                if (mode.equals("vector") && (!embedding.configured() || props.getMinScore()==null))
                    throw new IllegalStateException("REAL_EMBEDDING_OR_THRESHOLD_NOT_CONFIGURED");
                if (mode.equals("vector") && !protocol) {
                    String host = embedding.profile().providerId().toLowerCase(Locale.ROOT);
                    if (host.equals("localhost") || host.equals("127.0.0.1") || host.equals("::1")
                            || embedding.profile().model().toLowerCase(Locale.ROOT).contains("stub"))
                        throw new IllegalStateException("LOCAL_PROVIDER_REQUIRES_PROTOCOL_ONLY");
                }
                if (split.equals("test")) {
                    if (protocol || !options.containsKey("frozen-config")) throw new IllegalStateException("HOLDOUT_REQUIRES_FROZEN_CONFIG");
                    var frozen=JsonUtils.mapper().readTree(Files.readString(Path.of(options.get("frozen-config"))));
                    if (!frozen.equals(JsonUtils.mapper().valueToTree(config))) throw new IllegalStateException("FROZEN_CONFIG_MISMATCH");
                    // Per-mode create-new marker prevents accidental repeat of an official holdout run.
                    Files.writeString(Path.of(options.get("frozen-config")+"."+mode+".exposed"),Instant.now().toString(),StandardOpenOption.CREATE_NEW);
                }
                for (int i=0; i<warmup; i++) run(selected.get(i%selected.size()),mode,search,fulltext,formatter,props,new RetrievalDiagnostics());
                List<Observation> observations = new ArrayList<>();
                for (int repeat=0; repeat<repetitions; repeat++) for (Sample sample : selected) {
                    var diag = new RetrievalDiagnostics();
                    long start=System.nanoTime();
                    KnowledgeSearchResult result=run(sample,mode,search,fulltext,formatter,props,diag);
                    double elapsed=(System.nanoTime()-start)/1_000_000.0;
                    List<Long> actual=mode.equals("fulltext-legacy")
                            ? result.hits().stream().map(KnowledgeRetrievalHit::chunkId).distinct().limit(5).toList()
                            : result.formattedChunks().stream().map(MARKER::matcher).filter(m->m.find())
                            .map(m->Long.parseLong(m.group(1))).distinct().limit(5).toList();
                    List<Long> raw=diag.candidates().stream().map(VectorSearchHit::chunkId).distinct().limit(5).toList();
                    List<Long> validated=diag.vectorHits().stream().map(KnowledgeRetrievalHit::chunkId).distinct().limit(5).toList();
                    int violations=0;
                    for (var hit : result.hits()) if (actual.contains(hit.chunkId())) {
                        var current=mapper.selectById(hit.chunkId());
                        if (current==null || !sample.positionId().equals(current.getPositionId()) || !"ENABLED".equals(current.getStatus())
                                || !Objects.equals(current.getContentVersion(),hit.sourceVersion())
                                || (hit.retrievalType()==RetrievalType.VECTOR && !Objects.equals(current.getContentHash(),segmenter.sourceHash(current)))) violations++;
                    }
                    List<Map<String,Object>> candidates=diag.candidates().stream().map(h->Map.<String,Object>of(
                            "chunkId",h.chunkId(),"sourceVersion",h.sourceVersion(),"score",h.score(),"segmentNo",h.segmentNo())).toList();
                    observations.add(new Observation(sample,gold.get(sample.id()),actual,raw,validated,result.retrievalType().name(),
                            result.fallbackReason()==null?"NONE":result.fallbackReason().name(),elapsed,diag.timings(),candidates,violations));
                }
                // Report only synthetic sample IDs and source IDs, never interview text or candidate payloads.
                report.put("samples",observations.stream().map(o -> {
                    Map<String,Object> row=new LinkedHashMap<>();
                    row.put("id",o.sample.id()); row.put("groupId",o.sample.groupId()); row.put("positionId",o.sample.positionId());
                    row.put("category",o.sample.category()); row.put("expectedEmpty",o.sample.expectedEmpty());
                    row.put("expectedSources",o.expected); row.put("actualSources",o.actual); row.put("rawVectorSources",o.raw);
                    row.put("validatedVectorSources",o.validatedVector); row.put("candidates",o.candidates);
                    row.put("retrievalType",o.retrievalType); row.put("fallbackReason",o.fallbackReason);
                    row.put("elapsedMs",o.elapsedMs); row.put("timingsMs",o.timings); row.put("violations",o.violations); return row;
                }).toList());
                Map<String,Object> metrics=new LinkedHashMap<>(); metrics.put("overall",metrics(observations));
                for (String dimension : List.of("position","category","split")) {
                    metrics.put(dimension,observations.stream().collect(Collectors.groupingBy(o -> switch(dimension) {
                        case "position" -> String.valueOf(o.sample.positionId()); case "category" -> o.sample.category(); default -> o.sample.split();
                    },TreeMap::new,Collectors.collectingAndThen(Collectors.toList(),RagEvaluateCli::metrics))));
                }
                report.put("metrics",metrics);
                report.put("latencyMs",percentiles(observations.stream().map(Observation::elapsedMs).toList()));
                report.put("phaseLatencyMs",observations.stream().flatMap(o->o.timings.entrySet().stream()).collect(Collectors.groupingBy(
                        Map.Entry::getKey,TreeMap::new,Collectors.collectingAndThen(Collectors.mapping(Map.Entry::getValue,Collectors.toList()),RagEvaluateCli::percentiles))));
                report.put("hardware",Map.of("os",System.getProperty("os.name"),"arch",System.getProperty("os.arch"),
                        "processors",Runtime.getRuntime().availableProcessors(),"jvmMaxMemoryBytes",Runtime.getRuntime().maxMemory()));
                long faults=observations.stream().filter(o->Set.of("CONFIG_MISSING","PROFILE_MISMATCH","EMBEDDING_TIMEOUT","EMBEDDING_ERROR","QDRANT_TIMEOUT","QDRANT_ERROR","FULLTEXT_ERROR","BUDGET_EXHAUSTED").contains(o.fallbackReason)).count();
                boolean real=mode.equals("vector")&&!protocol&&faults==0;
                report.put("semanticQualityVerified",real); report.put("externalOrConfigFaults",faults);
                report.put("failureCount",faults);
                report.put("measuredEmbeddingAttempts",observations.stream().filter(o->o.timings.containsKey("embedding")).count());
                report.put("noQualifiedFallbackRate",(double)observations.stream().filter(o->o.fallbackReason.equals("NO_QUALIFIED_HITS")).count()/observations.size());
                report.put("externalFaultFallbackRate",(double)observations.stream().filter(o->Set.of("EMBEDDING_TIMEOUT","EMBEDDING_ERROR","QDRANT_TIMEOUT","QDRANT_ERROR").contains(o.fallbackReason)).count()/observations.size());
                boolean passed=observations.stream().noneMatch(o->o.violations>0) && faults==0;
                report.put("executionPassed",passed); report.put("status",passed?"COMPLETED":"FAILED");
                report.put("qualityAcceptance", "NOT_EVALUATED_REQUIRES_COMPARISON_GATE");
                exit=passed?0:1;
            }
        } catch (IllegalArgumentException e) { report.put("status","USAGE_OR_DATASET_ERROR"); report.put("errorCode",e.getMessage()); exit=2;
        } catch (Exception e) { report.put("status","NOT_VERIFIED"); report.put("errorCode", e instanceof IllegalStateException ? e.getMessage() : e.getClass().getSimpleName()); }
        if (options.containsKey("report")) RagIndexCli.writeReport(options.get("report"),report);
        System.out.println("evaluation status="+report.get("status")+" semanticQualityVerified="+report.get("semanticQualityVerified"));
        System.exit(exit);
    }

    static KnowledgeSearchResult run(Sample s,String mode,KnowledgeSearchService search,FulltextKnowledgeRetriever fulltext,
                                      KnowledgeContextFormatter formatter,RagProperties props,RetrievalDiagnostics diag) {
        var request=new KnowledgeSearchRequest(s.positionId(),s.questionText(),s.currentFollowup(),s.answerText(),List.of(s.skillCode()));
        if (!mode.equals("fulltext-legacy")) return search.retrieve(request,diag);
        long start=System.nanoTime();
        var hits=diag.measure("fulltext",()->fulltext.retrieveLegacy(s.positionId(),s.answerText(),Deadline.after(props.getTotalTimeoutMs())));
        var formatted=diag.measure("format",()->formatter.format(hits));
        return new KnowledgeSearchResult(hits,formatted,formatted.isEmpty()?RetrievalType.EMPTY:RetrievalType.FULLTEXT,null,
                (System.nanoTime()-start)/1_000_000,null,0,0,"");
    }

    static List<Long> resolve(Sample s,List<KnowledgeChunk> rows,KnowledgeSegmenter segmenter) {
        List<Long> ids=new ArrayList<>();
        for (Source expected : s.expectedSources()) {
            var matches=rows.stream().filter(c->s.positionId().equals(c.getPositionId()) && expected.title().equals(c.getTitle())).toList();
            if (matches.size()!=1 || !"ENABLED".equals(matches.get(0).getStatus())
                    || !expected.contentHash().equals(segmenter.sourceHash(matches.get(0))))
                throw new IllegalArgumentException("GOLD_SOURCE_MISSING_AMBIGUOUS_OR_CHANGED:"+s.id());
            ids.add(matches.get(0).getId());
        }
        return List.copyOf(ids);
    }

    static void validate(List<Sample> samples) {
        Set<String> ids=new HashSet<>(); Map<String,String> groups=new HashMap<>();
        for (Sample s:samples) {
            if (s.id()==null || !ids.add(s.id()) || s.groupId()==null || s.groupId().isBlank()
                    || !Set.of("dev","test").contains(s.split()) || s.positionId()==null || s.skillCode()==null
                    || s.expectedSources()==null || s.expectedEmpty()!=s.expectedSources().isEmpty()
                    || s.questionText()==null || s.currentFollowup()==null || s.answerText()==null)
                throw new IllegalArgumentException("INVALID_DATASET_SAMPLE");
            String previous=groups.putIfAbsent(s.groupId(),s.split());
            if (previous!=null&&!previous.equals(s.split())) throw new IllegalArgumentException("GROUP_SPLIT_LEAKAGE");
            if (new HashSet<>(s.expectedSources()).size()!=s.expectedSources().size()) throw new IllegalArgumentException("DUPLICATE_GOLD_SOURCE");
        }
        if (samples.size()<84 || samples.stream().filter(Sample::expectedEmpty).count()<14) throw new IllegalArgumentException("INSUFFICIENT_DATASET");
        for(String category:List.of("keyword","synonym","spoken","dontknow","long"))
            if(samples.stream().filter(s->!s.expectedEmpty()&&s.category().equals(category)).count()<14)
                throw new IllegalArgumentException("INSUFFICIENT_CATEGORY:"+category);
        for(String split:List.of("dev","test")) for(long position:List.of(1L,2L))
            if(samples.stream().noneMatch(s->s.split().equals(split)&&s.positionId()==position)) throw new IllegalArgumentException("SPLIT_POSITION_MISSING");
    }

    public static Map<String,Object> metrics(List<Observation> rows) {
        List<Observation> positive=rows.stream().filter(o->!o.sample.expectedEmpty()).toList();
        List<Observation> negative=rows.stream().filter(o->o.sample.expectedEmpty()).toList();
        Map<String,Object> result=new LinkedHashMap<>(); result.put("requests",rows.size()); result.put("positive",positive.size());
        for (String branch:List.of("final","rawVector","validatedVector")) {
            double recall=0,hit=0,mrr=0; int errors=0;
            for(var o:rows) {
                List<Long> actual=switch(branch) {case "rawVector"->o.raw; case "validatedVector"->o.validatedVector; default->o.actual;};
                if(o.sample.expectedEmpty()) { if(!actual.isEmpty()) errors++; continue; }
                long relevant=actual.stream().distinct().limit(5).filter(o.expected::contains).count();
                recall+=(double)relevant/o.expected.size(); hit+=relevant>0?1:0;
                for(int i=0;i<Math.min(5,actual.size());i++) if(o.expected.contains(actual.get(i))) {mrr+=1.0/(i+1);break;}
            }
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("recallAt5",positive.isEmpty()?null:recall/positive.size()); m.put("hitAt5",positive.isEmpty()?null:hit/positive.size());
            m.put("mrr",positive.isEmpty()?null:mrr/positive.size()); m.put("negativeErrors",errors); m.put("negativeCount",negative.size());
            m.put("negativeErrorRate",negative.isEmpty()?null:(double)errors/negative.size()); result.put(branch,m);
        }
        result.put("violations",rows.stream().mapToInt(Observation::violations).sum());
        result.put("retrievalTypes",rows.stream().collect(Collectors.groupingBy(Observation::retrievalType,TreeMap::new,Collectors.counting())));
        result.put("fallbackReasons",rows.stream().collect(Collectors.groupingBy(Observation::fallbackReason,TreeMap::new,Collectors.counting())));
        long fallbacks=rows.stream().filter(o->!o.fallbackReason.equals("NONE")).count();
        result.put("fallbackRate",rows.isEmpty()?0:(double)fallbacks/rows.size());
        return result;
    }

    static Map<String,Object> percentiles(List<Double> values) {
        var sorted=values.stream().sorted().toList();
        if(sorted.isEmpty())return Map.of("count",0);
        return Map.of("count",sorted.size(),"p50",sorted.get((int)Math.ceil(sorted.size()*0.5)-1),
                "p95",sorted.get((int)Math.ceil(sorted.size()*0.95)-1),"p99",sorted.get((int)Math.ceil(sorted.size()*0.99)-1),"max",sorted.get(sorted.size()-1));
    }
}
