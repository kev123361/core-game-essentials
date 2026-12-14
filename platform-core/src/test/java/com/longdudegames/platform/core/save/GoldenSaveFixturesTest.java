package com.longdudegames.platform.core.save;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.InputStream;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Verifies historical golden fixtures (both plain and gzipped) migrate cleanly to the current
 * schema while preserving unknown mod sections. Golden fixtures must never be deleted.
 */
class GoldenSaveFixturesTest {

  record RunStateV3(
      int turn, String commander, String difficulty, Map<String, Integer> resources) {}

  record NewProfileSection(boolean tutorialCompleted) {}

  @ParameterizedTest
  @ValueSource(strings = {"/saves/v1/sample_v1_plain.sav", "/saves/v1/sample_v1_gzip.sav"})
  void migratesGoldenV1FixtureThroughV2ToV3AndPreservesUnknownModSection(String resourcePath)
      throws Exception {
    SaveSection<RunStateV3> runSection =
        SaveSection.builder("game.run", RunStateV3.class)
            .currentVersion(3)
            .defaultValue(() -> new RunStateV3(1, "Default", "NORMAL", Map.of()))
            .migration(
                SectionMigration.step(
                    1,
                    node -> {
                      node.put("commander", node.get("leaderName").asText());
                      node.remove("leaderName");
                      node.put("difficulty", "NORMAL");
                    }))
            .migration(
                SectionMigration.step(
                    2,
                    node -> {
                      int gold = node.get("gold").asInt();
                      node.remove("gold");
                      ObjectNode res = node.putObject("resources");
                      res.put("gold", gold);
                      res.put("food", 10);
                    }))
            .build();

    // Newly introduced section absent from v1 fixture -> populated with default.
    SaveSection<NewProfileSection> newSection =
        SaveSection.builder("game.tutorial", NewProfileSection.class)
            .currentVersion(1)
            .defaultValue(new NewProfileSection(false))
            .build();

    SaveSectionRegistry registry = new SaveSectionRegistry();
    registry.register(runSection);
    registry.register(newSection);
    SaveCodec codec = new SaveCodec(registry);

    byte[] raw;
    try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
      assertThat(in).as("Golden fixture " + resourcePath).isNotNull();
      raw = in.readAllBytes();
    }

    SaveCodec.DecodedSave decoded = codec.decode(raw);
    assertThat(decoded.migrated()).isTrue();

    SaveDocument doc = decoded.document();
    assertThat(doc.metadata().gameId()).isEqualTo("hexalite");
    assertThat(doc.metadata().summary()).isEqualTo("Golden v1 run");
    assertThat(doc.metadata().mods())
        .containsExactly(new ModRecord("base", "0.1.0"), new ModRecord("extra_cards", "1.0.0"));

    RunStateV3 run = doc.section(runSection);
    assertThat(run.turn()).isEqualTo(7);
    assertThat(run.commander()).isEqualTo("Astra");
    assertThat(run.difficulty()).isEqualTo("NORMAL");
    assertThat(run.resources()).containsEntry("gold", 42).containsEntry("food", 10);

    assertThat(doc.section(newSection).tutorialCompleted()).isFalse();

    // Unknown mod section must survive migration untouched.
    assertThat(doc.unknownSections()).containsKey("extra_cards.state");
    assertThat(doc.unknownSections().get("extra_cards.state").data().get("bonusDrawn").asInt())
        .isEqualTo(3);

    // Re-encoding and re-decoding preserves everything cleanly without further migration.
    byte[] upgraded = codec.encode(doc, false).wireBytes();
    SaveCodec.DecodedSave roundTripped = codec.decode(upgraded);
    assertThat(roundTripped.migrated()).isFalse();
    assertThat(roundTripped.document().section(runSection)).isEqualTo(run);
    assertThat(roundTripped.document().unknownSections()).containsKey("extra_cards.state");
  }
}
