package com.longdudegames.platform.core.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class RegistryTest {

  private record CardDef(String name) {}

  @Test
  void resourceIdParsesValidatesOrdersAndSerializes() throws Exception {
    ResourceId farm = ResourceId.base("farm");
    ResourceId modCard = ResourceId.parse("mymod:units/heavy_knight.v2");

    assertThat(farm.toString()).isEqualTo("base:farm");
    assertThat(modCard.namespace()).isEqualTo("mymod");
    assertThat(modCard.path()).isEqualTo("units/heavy_knight.v2");
    assertThat(farm.compareTo(modCard)).isLessThan(0);

    ObjectMapper mapper = new ObjectMapper();
    String json = mapper.writeValueAsString(farm);
    assertThat(json).isEqualTo("\"base:farm\"");
    assertThat(mapper.readValue(json, ResourceId.class)).isEqualTo(farm);

    assertThatThrownBy(() -> ResourceId.parse("missing_colon"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ResourceId.parse("a:b:c"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ResourceId.parse("BadCaps:farm"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ResourceId.parse("base:../escape"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ResourceId.parse("base:foo//bar"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ResourceId.parse("base:trailing/"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void registryEnforcesDuplicatesOverridesAndFreeze() {
    RegistryKey<CardDef> key = RegistryKey.of(ResourceId.base("cards"), CardDef.class);
    Registry<CardDef> registry = new Registry<>(key);

    ResourceId farmId = ResourceId.base("farm");
    ResourceId hutId = ResourceId.base("foresters_hut");
    registry.register(farmId, new CardDef("Farm"));
    registry.register(hutId, new CardDef("Forester's Hut"));

    assertThat(registry.size()).isEqualTo(2);
    assertThat(registry.ids()).containsExactly(farmId, hutId);
    assertThat(registry.require(farmId).name()).isEqualTo("Farm");
    assertThat(registry.get(ResourceId.base("missing"))).isEmpty();
    assertThatThrownBy(() -> registry.require(ResourceId.base("missing")))
        .isInstanceOf(NoSuchElementException.class);

    assertThatThrownBy(() -> registry.register(farmId, new CardDef("Dup")))
        .isInstanceOf(IllegalStateException.class);

    registry.override(farmId, new CardDef("Modded Farm"));
    assertThat(registry.require(farmId).name()).isEqualTo("Modded Farm");

    registry.freeze();
    assertThat(registry.isFrozen()).isTrue();
    assertThatThrownBy(() -> registry.register(ResourceId.base("mine"), new CardDef("Mine")))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> registry.override(farmId, new CardDef("Late")))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void registriesContainerEnforcesTypeSafetyAndBulkFreeze() {
    Registries registries = new Registries();
    RegistryKey<CardDef> cardsKey = RegistryKey.of(ResourceId.base("cards"), CardDef.class);
    RegistryKey<String> wrongTypeKey = RegistryKey.of(ResourceId.base("cards"), String.class);

    Registry<CardDef> cards = registries.create(cardsKey);
    assertThat(registries.get(cardsKey)).isSameAs(cards);

    assertThatThrownBy(() -> registries.create(cardsKey)).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> registries.find(wrongTypeKey))
        .isInstanceOf(IllegalArgumentException.class);

    registries.freezeAll();
    assertThat(cards.isFrozen()).isTrue();
  }
}
