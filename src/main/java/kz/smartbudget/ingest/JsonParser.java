package kz.smartbudget.ingest;

import java.util.List;
import java.util.stream.IntStream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads a JSON array of statement objects; a missing key or null becomes an empty field. */
public final class JsonParser implements TransactionParser {

    private static final List<String> KEYS =
            List.of("reference", "date", "account", "amount", "currency", "merchant");
    private static final JsonMapper MAPPER =
            JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    @Override
    public List<RawRow> parseRows(String content) {
        JsonNode root = readTree(content);
        if (!root.isArray()) {
            throw new IllegalArgumentException("JSON statement must be an array of objects");
        }
        return IntStream.range(0, root.size())
                .mapToObj(index -> toRow(index + 1, root.get(index)))
                .toList();
    }

    private static JsonNode readTree(String content) {
        try {
            return MAPPER.readTree(content);
        } catch (JacksonException malformed) {
            throw new IllegalArgumentException("Malformed JSON statement", malformed);
        }
    }

    private static RawRow toRow(int position, JsonNode element) {
        if (!element.isObject()) {
            return new RawRow(position, element.toString(), List.of(element.toString()));
        }
        List<String> fields = KEYS.stream()
                .map(key -> element.path(key))
                .map(value -> value.isNull() || value.isMissingNode() ? "" : value.asString())
                .toList();
        return new RawRow(position, element.toString(), fields);
    }
}
