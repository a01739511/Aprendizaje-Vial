import fs from "node:fs";
import path from "node:path";

const sourceDir = path.resolve(process.argv[2] ?? "../assets/podium/vectores_sin-fondo");
const outputDir = path.resolve(process.argv[3] ?? "app/src/main/res/drawable");

const assets = {
  podium_frame: "m.svg",
  podium_character_j1: "j1.svg",
  podium_character_j2: "j2.svg",
  podium_character_j3: "j3.svg",
  podium_character_j4: "j4.svg",
  podium_base_1: "p1.svg",
  podium_base_2: "p2.svg",
  podium_base_3: "p3.svg",
  podium_base_4: "p4.svg",
};

function attribute(attributes, name) {
  const match = attributes.match(new RegExp(`${name}\\s*=\\s*["']([^"']*)["']`, "i"));
  return match?.[1] ?? null;
}

function numberAttribute(attributes, name, fallback = 1) {
  const value = attribute(attributes, name);
  const parsed = Number.parseFloat(value?.replace(/px$/i, "") ?? "");
  return Number.isFinite(parsed) ? parsed : fallback;
}

function isTransparentExportColor(color) {
  return color?.replace(/^#/, "").toLowerCase() === "fe00fe"
    || color?.replace(/^#/, "").toLowerCase() === "ff00ff";
}

function xmlEscape(value) {
  return value.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}

function compactLargePathData(data) {
  if (data.length <= 30000) return data;
  const minify = (digits) => data
    .replace(/-?\d+(?:\.\d+)?/g, (value) => {
      const scale = 10 ** digits;
      const number = Math.round(Number(value) * scale) / scale;
      return String(number);
    })
    .replace(/\s+/g, " ")
    .replace(/\s*,\s*/g, ",")
    .replace(/\s*([A-Za-z])\s*/g, "$1");

  const oneDecimal = minify(1);
  return oneDecimal.length <= 30000 ? oneDecimal : minify(0);
}

function splitLargePathData(data) {
  if (data.length <= 30000) return [data];
  // Keep all subpaths together whenever minification fits under aapt2's
  // resource-string limit. The source SVGs use even-odd fill across a whole
  // path; splitting it changes holes into opaque shapes (notably on J2/J4).
  const compact = compactLargePathData(data);
  if (compact.length <= 30000) return [compact];

  const starts = [...compact.matchAll(/(?=[Mm])/g)].map((match) => match.index);
  if (starts.length > 1) {
    return starts
      .map((start, index) => compact.slice(start, starts[index + 1]))
      .filter(Boolean)
      .map((segment) => compactLargePathData(segment));
  }
  return [compact];
}

function convertSvg(sourceName, outputName) {
  const sourcePath = path.join(sourceDir, sourceName);
  const source = fs.readFileSync(sourcePath, "utf8");
  const svgAttributes = source.match(/<svg\b([^>]*)>/i)?.[1] ?? "";
  const width = numberAttribute(svgAttributes, "width");
  const height = numberAttribute(svgAttributes, "height");

  const pathMatches = [...source.matchAll(/<path\b([^>]*?)(?:\/>|>)/gi)];
  const paths = pathMatches.flatMap((match) => {
    const attributes = match[1];
    const data = attribute(attributes, "d");
    const fill = attribute(attributes, "fill");
    const stroke = attribute(attributes, "stroke");

    if (!data || isTransparentExportColor(fill) || isTransparentExportColor(stroke)) {
      return [];
    }

    return splitLargePathData(data).map((segment) => {
      const lines = [
        "        <path",
        `            android:pathData="${xmlEscape(segment)}"`,
      ];
      if (!fill || fill.toLowerCase() === "none") {
        lines.push("            android:fillColor=\"@android:color/transparent\"");
      } else {
        lines.push(`            android:fillColor=\"${fill}\"`);
      }
      if (stroke && stroke.toLowerCase() !== "none") {
        lines.push(`            android:strokeColor=\"${stroke}\"`);
        const strokeWidth = attribute(attributes, "stroke-width");
        if (strokeWidth) lines.push(`            android:strokeWidth=\"${strokeWidth}\"`);
      }
      lines.push("            android:fillType=\"evenOdd\" />");
      return lines.join("\n");
    });
  });

  const xml = [
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>",
    "<!-- Converted from the supplied podium SVG. Export backgrounds/chroma keys are omitted. -->",
    "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"",
    `    android:width=\"${width}dp\"`,
    `    android:height=\"${height}dp\"`,
    `    android:viewportWidth=\"${width}\"`,
    `    android:viewportHeight=\"${height}\">`,
    ...paths,
    "</vector>",
    "",
  ].join("\n");

  fs.mkdirSync(outputDir, { recursive: true });
  fs.writeFileSync(path.join(outputDir, `${outputName}.xml`), xml, "utf8");
  console.log(`${sourceName} -> ${outputName}.xml (${paths.length} paths)`);
}

for (const [outputName, sourceName] of Object.entries(assets)) {
  convertSvg(sourceName, outputName);
}
