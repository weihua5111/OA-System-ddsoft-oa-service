import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.flowengine.studio.application.ai.generation.GenerationValidationOutcome;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.validation.StudioAiValidationIssue;
import org.flowengine.studio.application.ai.validation.StudioAiValidationResult;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DebugCompile {
    public static void main(String[] args) throws Exception {
        Path sirFile = Path.of(args[0]);
        ObjectMapper m = new ObjectMapper();
        SirDocument sir = m.readValue(Files.readString(sirFile), SirDocument.class);
        SirCatalogMapper mapper = new SirCatalogMapper();
        SirCatalogMapper.MappingOutcome mapping = mapper.map(sir, 1440, 900);
        System.out.println("mapped nodes=" + mapping.nodes().size() + " unmapped=" + mapping.unmapped().size());
        StrictGenerationValidatorAdapter adapter = new StrictGenerationValidatorAdapter();
        GenerationValidationOutcome first = adapter.compileAndValidate(mapping.nodes());
        System.out.println("first ok=" + first.ok() + " issues=" + first.issues().size());
        int n = 0;
        for (GenerationValidationIssue issue : first.issues()) {
            if (n++ >= 25) break;
            System.out.println("  ISSUE [" + issue.path() + "] " + issue.code() + ": " + issue.message());
        }
        StudioAiOutputValidator validator = StudioAiOutputValidator.defaultValidator();
        // build candidate doc like VisionDocumentCompiler
        Map<String, Object> root = new java.util.LinkedHashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        for (AiGeneratedNode node : mapping.nodes()) {
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", node.id());
            map.put("type", node.type());
            map.put("parentId", node.parentId());
            map.put("name", node.name());
            map.put("left", node.left());
            map.put("top", node.top());
            map.put("width", node.width());
            map.put("height", node.height());
            map.put("rotate", node.rotate());
            map.put("style", node.style());
            map.put("props", node.props());
            list.add(map);
        }
        root.put("nodes", list);
        com.fasterxml.jackson.databind.JsonNode doc = m.valueToTree(root);
        StudioAiValidationResult res = validator.validate(doc);
        System.out.println("validator ok=" + res.ok() + " issues=" + res.issues().size());
        int c = 0;
        for (StudioAiValidationIssue issue : res.issues()) {
            if (c++ >= 40) break;
            System.out.println("  V [" + issue.path() + "] " + issue.code() + ": " + issue.message());
        }
    }
}
