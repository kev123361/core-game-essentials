package com.longdudegames.platform.core.save;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Encodes and decodes {@link SaveDocument} instances using the framed {@code CGE1} wire format:
 *
 * <pre>
 * CGE1 sha256:&lt;64-hex-chars&gt;\n
 * &lt;UTF-8 JSON envelope bytes&gt;
 * </pre>
 *
 * <p>Release builds may gzip the entire framed byte stream. Decoding detects gzip vs. plain text by
 * magic bytes ({@code 0x1F 0x8B}), decompresses the entire stream so gzip CRC32/ISIZE are verified,
 * checks SHA-256 over the exact JSON payload bytes, runs per-section migrations on the Jackson
 * tree, and preserves unknown sections verbatim.
 */
public final class SaveCodec {
  public static final String HEADER_PREFIX = "CGE1 sha256:";
  private static final int MAX_DECOMPRESSED_BYTES = 64 * 1024 * 1024; // 64 MiB safety cap

  private final SaveSectionRegistry registry;
  private final ObjectMapper mapper;

  public SaveCodec(SaveSectionRegistry registry) {
    this(registry, defaultObjectMapper());
  }

  public SaveCodec(SaveSectionRegistry registry, ObjectMapper mapper) {
    this.registry = Objects.requireNonNull(registry, "registry");
    this.mapper = Objects.requireNonNull(mapper, "mapper");
  }

  public static ObjectMapper defaultObjectMapper() {
    return new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .enable(SerializationFeature.INDENT_OUTPUT);
  }

  public EncodedSave encode(SaveDocument document, boolean compress) {
    Objects.requireNonNull(document, "document");
    ObjectNode root = mapper.createObjectNode();
    SaveMetadata meta = document.metadata();
    root.put("envelopeSchema", meta.envelopeSchema());
    root.put("gameId", meta.gameId());
    root.put("gameVersion", meta.gameVersion());
    root.put("savedAt", meta.savedAt().toString());
    root.put("playtimeSeconds", meta.playtimeSeconds());
    root.put("summary", meta.summary());

    ArrayNode modsNode = root.putArray("mods");
    for (ModRecord mod : meta.mods()) {
      ObjectNode modObj = modsNode.addObject();
      modObj.put("id", mod.id());
      modObj.put("version", mod.version());
    }

    ObjectNode sectionsNode = root.putObject("sections");
    for (SaveSection<?> section : registry.all()) {
      Object value =
          document.hasSection(section) ? document.section(section) : section.createDefault();
      ObjectNode entry = sectionsNode.putObject(section.id());
      entry.put("version", section.currentVersion());
      entry.set("data", mapper.valueToTree(value));
    }
    for (Map.Entry<String, SaveDocument.RawSection> unknown :
        document.unknownSections().entrySet()) {
      if (!sectionsNode.has(unknown.getKey())) {
        ObjectNode entry = sectionsNode.putObject(unknown.getKey());
        entry.put("version", unknown.getValue().version());
        entry.set("data", unknown.getValue().data().deepCopy());
      }
    }

    byte[] jsonBytes;
    try {
      jsonBytes = mapper.writeValueAsBytes(root);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to serialize save envelope", e);
    }

    String checksum = sha256Hex(jsonBytes);
    byte[] headerBytes = (HEADER_PREFIX + checksum + "\n").getBytes(StandardCharsets.UTF_8);
    byte[] framed = new byte[headerBytes.length + jsonBytes.length];
    System.arraycopy(headerBytes, 0, framed, 0, headerBytes.length);
    System.arraycopy(jsonBytes, 0, framed, headerBytes.length, jsonBytes.length);

    byte[] wireBytes = compress ? gzip(framed) : framed;
    SaveMetadata finalMeta = meta.withPayloadChecksum(checksum);
    return new EncodedSave(wireBytes, finalMeta);
  }

  public DecodedSave decode(byte[] rawFileBytes) {
    Objects.requireNonNull(rawFileBytes, "rawFileBytes");
    if (rawFileBytes.length == 0) {
      throw new SaveCorruptionException("Save file is empty");
    }

    byte[] framed = isGzip(rawFileBytes) ? gunzipFully(rawFileBytes) : rawFileBytes;

    int newlineIdx = indexOfNewline(framed);
    if (newlineIdx < 0) {
      throw new SaveCorruptionException("Missing CGE1 header line");
    }
    String headerLine = new String(framed, 0, newlineIdx, StandardCharsets.UTF_8).trim();
    if (!headerLine.startsWith(HEADER_PREFIX)) {
      throw new SaveCorruptionException("Unrecognized save header: '" + headerLine + "'");
    }
    String expectedChecksum = headerLine.substring(HEADER_PREFIX.length()).trim();
    if (expectedChecksum.length() != 64) {
      throw new SaveCorruptionException("Malformed SHA-256 header");
    }

    int payloadOffset = newlineIdx + 1;
    int payloadLength = framed.length - payloadOffset;
    if (payloadLength <= 0) {
      throw new SaveCorruptionException("Save payload is empty");
    }
    byte[] jsonBytes = new byte[payloadLength];
    System.arraycopy(framed, payloadOffset, jsonBytes, 0, payloadLength);

    String actualChecksum = sha256Hex(jsonBytes);
    if (!expectedChecksum.equalsIgnoreCase(actualChecksum)) {
      throw new SaveCorruptionException(
          "Save checksum mismatch: expected " + expectedChecksum + ", got " + actualChecksum);
    }

    ObjectNode root = parseRootObject(jsonBytes);
    SaveMetadata metadata = parseMetadata(root, actualChecksum);

    JsonNode sectionsRaw = root.get("sections");
    if (sectionsRaw == null || !sectionsRaw.isObject()) {
      throw new SaveCorruptionException("Missing or invalid 'sections' object in save envelope");
    }
    ObjectNode sectionsObj = (ObjectNode) sectionsRaw;

    Map<String, Object> loadedSections = new LinkedHashMap<>();
    Map<String, SaveDocument.RawSection> unknownSections = new LinkedHashMap<>();
    boolean migrated = false;

    for (Map.Entry<String, JsonNode> entry : sectionsObj.properties()) {
      String sectionId = entry.getKey();
      JsonNode sectionWrapper = entry.getValue();
      if (!sectionWrapper.isObject()
          || !sectionWrapper.has("version")
          || !sectionWrapper.get("version").isIntegralNumber()
          || !sectionWrapper.has("data")) {
        throw new SaveCorruptionException("Malformed section wrapper for '" + sectionId + "'");
      }
      int storedVersion = sectionWrapper.get("version").intValue();
      JsonNode dataNode = sectionWrapper.get("data");

      var registeredOpt = registry.find(sectionId);
      if (registeredOpt.isEmpty()) {
        if (storedVersion < 1) {
          throw new SaveCorruptionException(
              "Invalid version " + storedVersion + " on unknown section '" + sectionId + "'");
        }
        unknownSections.put(
            sectionId, new SaveDocument.RawSection(storedVersion, dataNode.deepCopy()));
        continue;
      }

      SaveSection<?> section = registeredOpt.get();
      List<SectionMigration> path = section.migrationPathFrom(storedVersion);
      JsonNode workingNode = dataNode.deepCopy();
      if (!path.isEmpty()) {
        if (!workingNode.isObject()) {
          throw new SaveCorruptionException(
              "Cannot migrate non-object section '" + sectionId + "'");
        }
        ObjectNode mutableObj = (ObjectNode) workingNode;
        for (SectionMigration step : path) {
          step.apply(mutableObj);
        }
        migrated = true;
      }

      Object bound = bindSection(section, workingNode);
      loadedSections.put(sectionId, bound);
    }

    // Fill defaults for registered sections absent in older saves.
    for (SaveSection<?> section : registry.all()) {
      if (!loadedSections.containsKey(section.id())) {
        loadedSections.put(section.id(), section.createDefault());
        migrated = true;
      }
    }

    SaveDocument doc = new SaveDocument(metadata, loadedSections, unknownSections);
    return new DecodedSave(doc, actualChecksum, migrated);
  }

  public static boolean isGzip(byte[] bytes) {
    return bytes.length >= 2 && (bytes[0] & 0xFF) == 0x1F && (bytes[1] & 0xFF) == 0x8B;
  }

  public static String sha256Hex(byte[] data) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(md.digest(data));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  private Object bindSection(SaveSection<?> section, JsonNode node) {
    try {
      Object bound = mapper.treeToValue(node, section.dataType());
      if (bound == null) {
        throw new SaveCorruptionException("Section '" + section.id() + "' deserialized to null");
      }
      return bound;
    } catch (SaveCorruptionException e) {
      throw e;
    } catch (Exception e) {
      throw new SaveCorruptionException("Failed to deserialize section '" + section.id() + "'", e);
    }
  }

  private ObjectNode parseRootObject(byte[] jsonBytes) {
    try {
      JsonNode tree = mapper.readTree(jsonBytes);
      if (tree == null || !tree.isObject()) {
        throw new SaveCorruptionException("Save JSON root must be an object");
      }
      return (ObjectNode) tree;
    } catch (SaveCorruptionException e) {
      throw e;
    } catch (Exception e) {
      throw new SaveCorruptionException("Failed to parse save JSON", e);
    }
  }

  private SaveMetadata parseMetadata(ObjectNode root, String checksum) {
    try {
      int envelopeSchema = requireInt(root, "envelopeSchema");
      if (envelopeSchema > SaveMetadata.CURRENT_ENVELOPE_SCHEMA) {
        throw new SaveVersionTooNewException(
            "envelope", envelopeSchema, SaveMetadata.CURRENT_ENVELOPE_SCHEMA);
      }
      String gameId = requireText(root, "gameId");
      String gameVersion = requireText(root, "gameVersion");
      Instant savedAt = Instant.parse(requireText(root, "savedAt"));
      long playtimeSeconds = requireLong(root, "playtimeSeconds");
      String summary =
          root.has("summary") && root.get("summary").isTextual()
              ? root.get("summary").textValue()
              : "";

      List<ModRecord> mods = new ArrayList<>();
      JsonNode modsNode = root.get("mods");
      if (modsNode != null && modsNode.isArray()) {
        for (JsonNode m : modsNode) {
          if (m.isObject() && m.has("id") && m.has("version")) {
            mods.add(new ModRecord(m.get("id").asText(), m.get("version").asText()));
          }
        }
      }
      return new SaveMetadata(
          envelopeSchema, gameId, gameVersion, savedAt, playtimeSeconds, summary, mods, checksum);
    } catch (SaveCorruptionException e) {
      throw e;
    } catch (Exception e) {
      throw new SaveCorruptionException("Invalid save envelope metadata", e);
    }
  }

  private static int requireInt(ObjectNode node, String field) {
    JsonNode v = node.get(field);
    if (v == null || !v.isIntegralNumber()) {
      throw new SaveCorruptionException("Missing integer field '" + field + "'");
    }
    return v.intValue();
  }

  private static long requireLong(ObjectNode node, String field) {
    JsonNode v = node.get(field);
    if (v == null || !v.isIntegralNumber()) {
      throw new SaveCorruptionException("Missing long field '" + field + "'");
    }
    return v.longValue();
  }

  private static String requireText(ObjectNode node, String field) {
    JsonNode v = node.get(field);
    if (v == null || !v.isTextual() || v.textValue().isBlank()) {
      throw new SaveCorruptionException("Missing string field '" + field + "'");
    }
    return v.textValue();
  }

  private static int indexOfNewline(byte[] bytes) {
    for (int i = 0; i < bytes.length; i++) {
      if (bytes[i] == '\n') {
        return i;
      }
    }
    return -1;
  }

  private static byte[] gzip(byte[] plain) {
    try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
        GZIPOutputStream gz = new GZIPOutputStream(baos)) {
      gz.write(plain);
      gz.finish();
      return baos.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException("Failed to gzip save payload", e);
    }
  }

  private static byte[] gunzipFully(byte[] compressed) {
    try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressed));
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] buf = new byte[8192];
      int total = 0;
      int read;
      while ((read = gis.read(buf)) != -1) {
        total += read;
        if (total > MAX_DECOMPRESSED_BYTES) {
          throw new SaveCorruptionException("Decompressed save exceeds safety limit");
        }
        out.write(buf, 0, read);
      }
      return out.toByteArray();
    } catch (SaveCorruptionException e) {
      throw e;
    } catch (IOException e) {
      throw new SaveCorruptionException("Corrupt gzip save stream", e);
    }
  }

  public record EncodedSave(byte[] wireBytes, SaveMetadata metadata) {}

  public record DecodedSave(SaveDocument document, String payloadChecksum, boolean migrated) {}
}
