package com.twd.doccenter.module.search.ai;

import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.module.search.service.SearchActivationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
@RequiredArgsConstructor
public class EmbeddingClient {
    private final AiSearchProperties properties;
    private final SearchHttpClient http;
    private final SearchActivationService activation;
    public List<Double> embed(String text) {
        activation.requireActive();
        var result = http.send(properties.getEmbeddingEndpoint(),"POST",Map.of("model",properties.getEmbeddingModel(),"input",text),properties.getEmbeddingApiKey(),true);
        var vector = result.path("data").path(0).path("embedding");
        if (!vector.isArray() || vector.size()!=properties.getDimensions()) throw new SearchProviderException("embedding_dimensions");
        List<Double> values = new ArrayList<>();
        for (var value : vector) {
            if (!value.isNumber() || !Double.isFinite(value.asDouble())) throw new SearchProviderException("embedding_invalid");
            values.add(value.asDouble());
        }
        if (values.stream().allMatch(v -> v==0)) throw new SearchProviderException("embedding_invalid");
        return values;
    }
}
