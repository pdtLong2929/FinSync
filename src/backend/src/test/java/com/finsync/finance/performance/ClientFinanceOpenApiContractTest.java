package com.finsync.finance.performance;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.yaml.snakeyaml.Yaml;
import com.finsync.analysis.controller.AnalysisController;
import com.finsync.analysis.service.AnalysisService;
import com.finsync.analysis.service.SuggestionApplicationService;
import com.finsync.auth.controller.AuthController;
import com.finsync.auth.service.AuthService;
import com.finsync.finance.controller.BudgetController;
import com.finsync.finance.controller.CategoryController;
import com.finsync.finance.controller.NotificationController;
import com.finsync.finance.controller.OverviewController;
import com.finsync.finance.controller.ReportController;
import com.finsync.finance.controller.SavingsGoalController;
import com.finsync.finance.controller.TransactionController;
import com.finsync.finance.controller.TransferController;
import com.finsync.finance.controller.WalletController;
import com.finsync.finance.service.BudgetService;
import com.finsync.finance.service.CategoryService;
import com.finsync.finance.service.NotificationService;
import com.finsync.finance.service.ReportService;
import com.finsync.finance.service.SavingsGoalService;
import com.finsync.finance.service.TransactionAttachmentService;
import com.finsync.finance.service.TransactionService;
import com.finsync.finance.service.TransactionUndoService;
import com.finsync.finance.service.TransferService;
import com.finsync.finance.service.WalletService;
import com.finsync.groups.controller.GroupBalanceController;
import com.finsync.groups.controller.GroupController;
import com.finsync.groups.controller.GroupExpenseController;
import com.finsync.groups.controller.InvitationController;
import com.finsync.groups.controller.SettlementController;
import com.finsync.groups.service.GroupBalanceService;
import com.finsync.groups.service.GroupExpenseService;
import com.finsync.groups.service.GroupService;
import com.finsync.groups.service.InvitationService;
import com.finsync.groups.service.SettlementService;

@WebMvcTest(controllers = {
    AuthController.class,
    OverviewController.class,
    WalletController.class,
    CategoryController.class,
    TransactionController.class,
    TransferController.class,
    BudgetController.class,
    ReportController.class,
    GroupController.class,
    GroupExpenseController.class,
    GroupBalanceController.class,
    SettlementController.class,
    InvitationController.class,
    SavingsGoalController.class,
    AnalysisController.class,
    NotificationController.class,
})
@AutoConfigureMockMvc(addFilters = false)
@EnableConfigurationProperties(SpringDocConfigProperties.class)
@ImportAutoConfiguration({
    SpringDocConfiguration.class,
    SpringDocSpecPropertiesConfiguration.class,
    SpringDocWebMvcConfiguration.class,
})
class ClientFinanceOpenApiContractTest {

    private static final Set<String> HTTP_METHODS =
        Set.of("get", "post", "put", "patch", "delete", "options", "head", "trace");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean private AuthService authService;
    @MockBean private WalletService walletService;
    @MockBean private CategoryService categoryService;
    @MockBean private TransactionService transactionService;
    @MockBean private TransactionUndoService transactionUndoService;
    @MockBean private TransactionAttachmentService transactionAttachmentService;
    @MockBean private TransferService transferService;
    @MockBean private BudgetService budgetService;
    @MockBean private ReportService reportService;
    @MockBean private GroupService groupService;
    @MockBean private InvitationService invitationService;
    @MockBean private GroupExpenseService groupExpenseService;
    @MockBean private GroupBalanceService groupBalanceService;
    @MockBean private SettlementService settlementService;
    @MockBean private SavingsGoalService savingsGoalService;
    @MockBean private AnalysisService analysisService;
    @MockBean private SuggestionApplicationService suggestionApplicationService;
    @MockBean private NotificationService notificationService;

    @Test
    @SuppressWarnings("unchecked")
    void generatedOperationsAndSchemasMatchTheClientContract() throws Exception {
        Path contractPath = Path.of("../../specs/002-client-finance/contracts/client-finance.openapi.yaml")
            .toAbsolutePath()
            .normalize();
        JsonNode contract = objectMapper.valueToTree(
            new Yaml().load(Files.readString(contractPath))
        );
        JsonNode contractPaths = contract.path("paths");
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode generated = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode generatedPaths = generated.path("paths");
        Set<String> expectedOperations = operationKeys(contractPaths, "");
        Set<String> generatedOperations = operationKeys(generatedPaths, "/v1");
        Set<String> contractMismatches = new HashSet<>();

        assertTrue(expectedOperations.equals(generatedOperations),
            "OpenAPI operation mismatch; missing from SpringDoc: "
                + difference(expectedOperations, generatedOperations)
                + "; undocumented SpringDoc operations: "
                + difference(generatedOperations, expectedOperations));

        Iterator<Map.Entry<String, JsonNode>> paths = contractPaths.fields();
        while (paths.hasNext()) {
            Map.Entry<String, JsonNode> pathEntry = paths.next();
            JsonNode generatedPath = generatedPaths.path("/v1" + pathEntry.getKey());
            Iterator<Map.Entry<String, JsonNode>> operations = pathEntry.getValue().fields();
            while (operations.hasNext()) {
                Map.Entry<String, JsonNode> operationEntry = operations.next();
                String method = operationEntry.getKey();
                if (!HTTP_METHODS.contains(method)) {
                    continue;
                }
                String context = method.toUpperCase() + " " + pathEntry.getKey();
                JsonNode expectedOperation = operationEntry.getValue();
                JsonNode generatedOperation = generatedPath.path(method);
                assertTrue(
                    expectedOperation.path("operationId").asText()
                        .equals(generatedOperation.path("operationId").asText()),
                    "operationId mismatch for " + context
                );
                JsonNode contractPathItem = pathEntry.getValue();
                Set<String> expectedParameters = parameterKeys(
                    contractPathItem,
                    expectedOperation,
                    contract.path("components").path("parameters")
                );
                Set<String> actualParameters = parameterKeys(
                    generatedPath,
                    generatedOperation,
                    generated.path("components").path("parameters")
                );
                if (!expectedParameters.equals(actualParameters)) {
                    contractMismatches.add(
                        "Parameter mismatch for " + context + "; missing from SpringDoc: "
                            + difference(expectedParameters, actualParameters)
                            + "; undocumented: " + difference(actualParameters, expectedParameters)
                    );
                }
                for (String parameterKey : expectedParameters) {
                    JsonNode expectedParameter = findParameter(
                        contractPathItem,
                        expectedOperation,
                        contract.path("components").path("parameters"),
                        parameterKey
                    );
                    JsonNode actualParameter = findParameter(
                        generatedPath,
                        generatedOperation,
                        generated.path("components").path("parameters"),
                        parameterKey
                    );
                    if (!actualParameter.isMissingNode()
                        && expectedParameter.path("required").asBoolean()
                            != actualParameter.path("required").asBoolean()) {
                        contractMismatches.add(
                            "Required flag mismatch for parameter " + parameterKey + " in " + context
                        );
                    }
                }

                JsonNode expectedResponses = expectedOperation.path("responses");
                Iterator<String> responseCodes = expectedResponses.fieldNames();
                while (responseCodes.hasNext()) {
                    String responseCode = responseCodes.next();
                    if (responseCode.equals("default")) {
                        continue;
                    }
                    JsonNode expectedResponse = expectedResponses.path(responseCode);
                    JsonNode actualResponse = generatedOperation.path("responses").path(responseCode);
                    if (actualResponse.isMissingNode()) {
                        contractMismatches.add(
                            "Missing response " + responseCode + " for " + context
                        );
                        continue;
                    }
                    assertContentSchemasMatch(
                        expectedResponse.path("content"),
                        actualResponse.path("content"),
                        contract.path("components").path("schemas"),
                        generated.path("components").path("schemas"),
                        context + " response " + responseCode,
                        contractMismatches
                    );
                }
                assertContentSchemasMatch(
                    expectedOperation.path("requestBody").path("content"),
                    generatedOperation.path("requestBody").path("content"),
                    contract.path("components").path("schemas"),
                    generated.path("components").path("schemas"),
                    context + " request",
                    contractMismatches
                );
                JsonNode expectedRequestBody = expectedOperation.path("requestBody");
                if (!expectedRequestBody.isMissingNode()) {
                    JsonNode actualRequestBody = generatedOperation.path("requestBody");
                    if (actualRequestBody.isMissingNode()
                        || expectedRequestBody.path("required").asBoolean(false)
                            != actualRequestBody.path("required").asBoolean(false)) {
                        contractMismatches.add("Request body requirement mismatch for " + context);
                    }
                }
            }
        }
        assertTrue(contractMismatches.isEmpty(), String.join("\n", contractMismatches));
    }

    private static Set<String> operationKeys(JsonNode paths, String pathPrefix) {
        Set<String> keys = new HashSet<>();
        Iterator<Map.Entry<String, JsonNode>> pathEntries = paths.fields();
        while (pathEntries.hasNext()) {
            Map.Entry<String, JsonNode> pathEntry = pathEntries.next();
            String path = pathEntry.getKey().startsWith(pathPrefix)
                ? pathEntry.getKey().substring(pathPrefix.length())
                : pathEntry.getKey();
            Iterator<String> methods = pathEntry.getValue().fieldNames();
            while (methods.hasNext()) {
                String method = methods.next();
                if (HTTP_METHODS.contains(method)) {
                    keys.add(method + " " + path);
                }
            }
        }
        return keys;
    }

    private static Set<String> difference(Set<String> left, Set<String> right) {
        Set<String> result = new HashSet<>(left);
        result.removeAll(right);
        return result;
    }

    private static Set<String> parameterKeys(
        JsonNode pathItem,
        JsonNode operation,
        JsonNode parameterDefinitions
    ) {
        Set<String> keys = new HashSet<>();
        for (JsonNode parameter : pathItem.path("parameters")) {
            JsonNode resolved = resolveParameter(parameter, parameterDefinitions);
            keys.add(resolved.path("in").asText() + ":" + resolved.path("name").asText());
        }
        for (JsonNode parameter : operation.path("parameters")) {
            JsonNode resolved = resolveParameter(parameter, parameterDefinitions);
            keys.add(resolved.path("in").asText() + ":" + resolved.path("name").asText());
        }
        return keys;
    }

    private static JsonNode findParameter(
        JsonNode pathItem,
        JsonNode operation,
        JsonNode parameterDefinitions,
        String key
    ) {
        for (JsonNode parameter : pathItem.path("parameters")) {
            JsonNode resolved = resolveParameter(parameter, parameterDefinitions);
            if ((resolved.path("in").asText() + ":" + resolved.path("name").asText()).equals(key)) {
                return resolved;
            }
        }
        for (JsonNode parameter : operation.path("parameters")) {
            JsonNode resolved = resolveParameter(parameter, parameterDefinitions);
            if ((resolved.path("in").asText() + ":" + resolved.path("name").asText()).equals(key)) {
                return resolved;
            }
        }
        return objectMapperMissingNode();
    }

    private static JsonNode resolveParameter(JsonNode parameter, JsonNode parameterDefinitions) {
        String reference = parameter.path("$ref").asText();
        String prefix = "#/components/parameters/";
        return reference.startsWith(prefix)
            ? parameterDefinitions.path(reference.substring(prefix.length()))
            : parameter;
    }

    private static JsonNode objectMapperMissingNode() {
        return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
    }

    private static void assertContentSchemasMatch(
        JsonNode expectedContent,
        JsonNode generatedContent,
        JsonNode contractSchemas,
        JsonNode generatedSchemas,
        String context,
        Set<String> mismatches
    ) {
        if (!expectedContent.isObject()) {
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> mediaTypes = expectedContent.fields();
        while (mediaTypes.hasNext()) {
            Map.Entry<String, JsonNode> mediaType = mediaTypes.next();
            JsonNode expectedSchema = mediaType.getValue().path("schema");
            if (expectedSchema.isMissingNode()) {
                continue;
            }
            JsonNode actualSchema = generatedContent.path(mediaType.getKey()).path("schema");
            if (actualSchema.isMissingNode()) {
                actualSchema = generatedContent.path("*/*").path("schema");
            }
            if (actualSchema.isMissingNode()) {
                mismatches.add(
                    "Missing " + mediaType.getKey() + " schema for " + context
                        + "; generated content: " + generatedContent
                );
                continue;
            }
            assertSchemaPropertiesMatch(
                expectedSchema,
                actualSchema,
                contractSchemas,
                generatedSchemas,
                context + " " + mediaType.getKey(),
                mismatches
            );
        }
    }

    private static void assertSchemaPropertiesMatch(
        JsonNode expectedSchema,
        JsonNode actualSchema,
        JsonNode contractSchemas,
        JsonNode generatedSchemas,
        String context,
        Set<String> mismatches
    ) {
        JsonNode expected = dereference(expectedSchema, contractSchemas);
        JsonNode actual = dereference(actualSchema, generatedSchemas);
        Map<String, JsonNode> expectedProperties = schemaProperties(expected, contractSchemas);
        Map<String, JsonNode> actualProperties = schemaProperties(actual, generatedSchemas);
        for (Map.Entry<String, JsonNode> expectedProperty : expectedProperties.entrySet()) {
            String name = expectedProperty.getKey();
            if (!actualProperties.containsKey(name)) {
                mismatches.add(
                    "Generated schema for " + context + " is missing property '" + name + "'."
                );
                continue;
            }
            assertSchemaPropertiesMatch(
                expectedProperty.getValue(),
                actualProperties.get(name),
                contractSchemas,
                generatedSchemas,
                context + "." + name,
                mismatches
            );
        }
        if (expected.has("items") && actual.has("items")) {
            assertSchemaPropertiesMatch(
                expected.path("items"),
                actual.path("items"),
                contractSchemas,
                generatedSchemas,
                context + "[]",
                mismatches
            );
        }
    }

    private static Map<String, JsonNode> schemaProperties(JsonNode schema, JsonNode schemas) {
        JsonNode resolved = dereference(schema, schemas);
        Map<String, JsonNode> properties = new HashMap<>();
        JsonNode directProperties = resolved.path("properties");
        Iterator<Map.Entry<String, JsonNode>> fields = directProperties.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            properties.put(field.getKey(), field.getValue());
        }
        JsonNode allOf = resolved.path("allOf");
        if (allOf.isArray()) {
            for (JsonNode part : allOf) {
                properties.putAll(schemaProperties(part, schemas));
            }
        }
        return properties;
    }

    private static JsonNode dereference(JsonNode schema, JsonNode schemas) {
        String reference = schema.path("$ref").asText();
        String prefix = "#/components/schemas/";
        if (reference.startsWith(prefix)) {
            return schemas.path(reference.substring(prefix.length()));
        }
        return schema;
    }
}
