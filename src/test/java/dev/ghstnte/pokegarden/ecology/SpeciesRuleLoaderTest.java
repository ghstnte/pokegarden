package dev.ghstnte.pokegarden.ecology;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeciesRuleLoaderTest {
    @ParameterizedTest
    @CsvSource({
            "malformed.json, appearance.target, invalid JSON",
            "unknown-item.json, visit.id, item:rock",
            "negative-target.json, resident.all[1].target, -3"
    })
    void brokenFilesIdentifyTheProblem(String file, String path, String problem) throws IOException {
        try (Reader input = new InputStreamReader(getClass().getResourceAsStream("/ecology/" + file),
                StandardCharsets.UTF_8)) {
            reject(file, input, path, problem);
        }
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            '{"xor":[]}', appearance.xor, []
            '{"all":[]}', appearance.all, []
            '{"not":[]}', appearance.not, []
            '{"any":true}', appearance.any, true
            '{"target":2}', appearance.kind, <missing>
            '{"kind":"weather"}', appearance.kind, weather
            '{"kind":"garden_rank"}', appearance.target, <missing>
            '{"kind":"garden_rank","target":"1"}', appearance.target, "1"
            '{"kind":"garden_rank","target":2.5}', appearance.target, 2.5
            '{"kind":"garden_rank","target":2147483648}', appearance.target, 2147483648
            '{"kind":"garden_rank","target":1,"target":2}', appearance.target, Duplicate
            '{"kind":"plant_count","id":"leafy_tree","target":1}', appearance.id, leafy_tree
            '{"kind":"plant_count","id":"terrain:meadow","target":1}', appearance.id, terrain:meadow
            '{"kind":"loose_item_count","id":"item:leaf_cluster","reachable":false,"target":1}', appearance.reachable, false
            '{"kind":"loose_item_count","id":"item:leaf_cluster","reachable":"true","target":1}', appearance.reachable, "true"
            '{"kind":"item_consumed_count","id":"item:leaf_cluster","scope":"lifetime","target":3}', appearance.scope, lifetime
            '{"kind":"path_exists","target":0}', appearance.target, 0
            '{"ref":"appearance"}', appearance.ref, appearance
            """)
    void invalidNodesAreRejected(String node, String path, String problem) {
        String json = """
                {"species":"species:caterpie","appearance":%s,
                 "visit":{"ref":"appearance"},"resident":{"kind":"path_exists"}}
                """.formatted(node);
        reject("bad.json", new StringReader(json), path, problem);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            '{"species":"species:\\uZZZZ"}', species, invalid JSON
            '{"species":"species:unknown"}', species, species:unknown
            '{"species":"species:caterpie"}', appearance, <missing>
            '{"species":"species:caterpie","appearance":{"kind":"path_exists"}}', visit, <missing>
            '{"species":"species:caterpie"} {}', $, invalid JSON
            '{species:"species:caterpie"}', $, invalid JSON
            """)
    void invalidDocumentsAreRejected(String json, String path, String problem) {
        reject("bad.json", new StringReader(json), path, problem);
    }

    private void reject(String file, Reader input, String path, String problem) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> SpeciesRuleLoader.parse(file, "caterpie", input));
        String message = error.getMessage();
        assertTrue(message.contains(file), message);
        assertTrue(message.contains(path), message);
        assertTrue(message.contains(problem), message);
    }
}
