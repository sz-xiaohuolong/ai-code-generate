package com.xhl.aicodegenerate.evaluation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 各槽位保留独立供应商配置，复用现有出站客户端并共用一个批次预算。 */
final class LiveBrowserModels implements AutoCloseable {
    private final List<EvaluationLiveModels> clients = new ArrayList<>();
    private final Map<String, Object> metadata = new LinkedHashMap<>();
    private final EvaluationModelSet models;

    LiveBrowserModels(Map<String, String> environment, EvaluationBudget budget) {
        try {
            var primary = slot("PRIMARY", environment, budget);
            var routing = slot("ROUTING", environment, budget);
            var standard = slot("STANDARD", environment, budget);
            var reasoning = slot("REASONING", environment, budget);
            models = new EvaluationModelSet(primary.models().primary(), routing.models().primary(),
                    standard.models().standard(), reasoning.models().reasoning());
        } catch (RuntimeException error) { close(); throw error; }
    }

    private EvaluationLiveModels slot(String slot, Map<String, String> source, EvaluationBudget budget) {
        String prefix = "S2_" + slot + "_";
        var values = new LinkedHashMap<String, String>();
        for (String key : List.of("BASE_URL", "API_KEY", "NAME", "MAX_OUTPUT_TOKENS")) {
            String value = source.get(prefix + key);
            if (value == null || value.isBlank()) throw new EvaluationConfigurationException("真实浏览器缺少配置 " + prefix + key);
            values.put("EVAL_MODEL_" + key, value);
        }
        String tokenValue = values.get("EVAL_MODEL_MAX_OUTPUT_TOKENS");
        if (!tokenValue.matches("[0-9]{1,4}") || Integer.parseInt(tokenValue) < 1 || Integer.parseInt(tokenValue) > 4096)
            throw new EvaluationConfigurationException("真实浏览器单次输出上限必须为 1～4096");
        values.put("EVAL_MODEL_TIMEOUT_SECONDS", "120");
        if (source.containsKey(prefix + "THINKING")) values.put("EVAL_MODEL_THINKING", source.get(prefix + "THINKING"));
        var client = EvaluationLiveModels.from(values, budget);
        clients.add(client); metadata.put(slot.toLowerCase(java.util.Locale.ROOT), client.metadata());
        return client;
    }

    EvaluationModelSet models() { return models; }
    Map<String, Object> metadata() { return Map.copyOf(metadata); }

    @Override public void close() {
        RuntimeException failure = null;
        for (var client : clients) {
            try { client.close(); }
            catch (RuntimeException error) { if (failure == null) failure = error; else failure.addSuppressed(error); }
        }
        if (failure != null) throw failure;
    }
}
