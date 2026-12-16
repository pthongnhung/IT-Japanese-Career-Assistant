package com.ijca.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Kiểm tra hợp đồng OpenAPI 3.1 gốc tại docs/ijca/srs/openapi.yaml (chạy được cả ở local và CI).
 *
 * Lưu ý kỹ thuật: File docs/ijca/srs/openapi.yaml dùng YAML 1.2 anchors/aliases (&id001/*id001,
 * &id002/*id002, &id003/*id003 với hơn 200 lượt tham chiếu). Do đó test nạp qua SnakeYAML SafeConstructor
 * để giải tham chiếu YAML alias an toàn trước khi đưa vào OpenAPIV3Parser kiểm tra OpenAPI 3.1.0,
 * giữ nguyên 100% file gốc không chỉnh sửa.
 */
class OpenApiContractValidationTest {

    private static Path resolveContractPath() {
        Path fromBackendDir = Path.of("..", "docs", "ijca", "srs", "openapi.yaml").normalize();
        if (Files.exists(fromBackendDir)) {
            return fromBackendDir;
        }
        Path fromRepoRoot = Path.of("docs", "ijca", "srs", "openapi.yaml").normalize();
        if (Files.exists(fromRepoRoot)) {
            return fromRepoRoot;
        }
        throw new IllegalStateException("Cannot locate docs/ijca/srs/openapi.yaml from " + Path.of("").toAbsolutePath());
    }

    @Test
    void srsOpenApi31ContractShouldBeValidWithUniqueOperationIdsAndResolvableRefs() throws IOException {
        Path contractPath = resolveContractPath();
        assertThat(contractPath).exists();

        LoaderOptions loaderOptions = new LoaderOptions();
        loaderOptions.setMaxAliasesForCollections(500);
        loaderOptions.setAllowDuplicateKeys(false);

        Object parsedYaml;
        try (Reader reader = Files.newBufferedReader(contractPath, StandardCharsets.UTF_8)) {
            Yaml yaml = new Yaml(new SafeConstructor(loaderOptions));
            parsedYaml = yaml.load(reader);
        }
        assertThat(parsedYaml).isInstanceOf(Map.class);

        ObjectMapper objectMapper = new ObjectMapper();
        String resolvedJson = objectMapper.writeValueAsString(parsedYaml);

        ParseOptions options = new ParseOptions();
        options.setResolve(true);

        SwaggerParseResult parseResult = new OpenAPIV3Parser().readContents(resolvedJson, null, options);

        assertThat(parseResult.getMessages())
                .as("OpenAPI 3.1 parser messages for %s", contractPath)
                .isNullOrEmpty();

        OpenAPI openAPI = parseResult.getOpenAPI();
        assertThat(openAPI).isNotNull();
        assertThat(openAPI.getOpenapi()).isEqualTo("3.1.0");
        assertThat(openAPI.getInfo()).isNotNull();
        assertThat(openAPI.getInfo().getTitle()).isEqualTo("IT Japanese Career Assistant");
        assertThat(openAPI.getInfo().getVersion()).isNotBlank();
        assertThat(openAPI.getServers())
                .isNotEmpty()
                .anySatisfy(server -> assertThat(server.getUrl()).isEqualTo("/api/v1"));

        assertThat(openAPI.getPaths()).isNotEmpty();

        Set<String> operationIds = new HashSet<>();
        int totalOperations = 0;

        for (Map.Entry<String, PathItem> pathEntry : openAPI.getPaths().entrySet()) {
            String pathKey = pathEntry.getKey();
            Map<PathItem.HttpMethod, Operation> operations = pathEntry.getValue().readOperationsMap();
            assertThat(operations)
                    .as("Path %s must declare at least one HTTP operation", pathKey)
                    .isNotEmpty();

            for (Map.Entry<PathItem.HttpMethod, Operation> opEntry : operations.entrySet()) {
                totalOperations++;
                Operation operation = opEntry.getValue();
                String label = opEntry.getKey() + " " + pathKey;

                assertThat(operation.getOperationId())
                        .as("operationId for %s", label)
                        .isNotBlank();
                assertThat(operationIds.add(operation.getOperationId()))
                        .as("Duplicate operationId '%s' at %s", operation.getOperationId(), label)
                        .isTrue();
                assertThat(operation.getSummary())
                        .as("summary for %s", label)
                        .isNotBlank();
                assertThat(operation.getTags())
                        .as("tags for %s", label)
                        .isNotEmpty();
                assertThat(operation.getResponses())
                        .as("responses for %s", label)
                        .isNotEmpty();
            }
        }

        assertThat(totalOperations).isGreaterThan(0);

        JsonNode rootNode = objectMapper.readTree(resolvedJson);
        List<String> unresolvedRefs = new ArrayList<>();
        collectUnresolvedLocalRefs(rootNode, rootNode, unresolvedRefs);

        assertThat(unresolvedRefs)
                .as("All internal $ref pointers in openapi.yaml must resolve")
                .isEmpty();
    }

    private void collectUnresolvedLocalRefs(JsonNode root, JsonNode current, List<String> unresolvedRefs) {
        if (current == null) {
            return;
        }
        if (current.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = current.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if ("$ref".equals(entry.getKey()) && entry.getValue().isTextual()) {
                    String ref = entry.getValue().asText();
                    if (ref.startsWith("#/")) {
                        String jsonPointer = ref.substring(1);
                        JsonNode target = root.at(jsonPointer);
                        if (target.isMissingNode()) {
                            unresolvedRefs.add(ref);
                        }
                    }
                } else {
                    collectUnresolvedLocalRefs(root, entry.getValue(), unresolvedRefs);
                }
            }
        } else if (current.isArray()) {
            for (JsonNode item : current) {
                collectUnresolvedLocalRefs(root, item, unresolvedRefs);
            }
        }
    }
}
