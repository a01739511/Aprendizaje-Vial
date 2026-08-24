import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const androidRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const resourceDir = path.resolve(process.argv[2] ?? path.join(androidRoot, "assets/source"));
const inputPath = path.join(resourceDir, process.argv[3] ?? "logo.svg");
const outputPath = path.join(resourceDir, process.argv[4] ?? "logo_limpio.svg");
const minimumOpacity = 0.72;

function attr(attrs, name) {
  const match = attrs.match(new RegExp(`${name}=["']([^"']*)["']`, "i"));
  return match ? match[1] : null;
}

function rgbFromHex(value) {
  if (!value || value === "none" || !value.startsWith("#")) return null;
  let hex = value.slice(1);
  if (hex.length === 3) hex = hex.split("").map((c) => c + c).join("");
  if (hex.length !== 6) return null;
  const number = Number.parseInt(hex, 16);
  if (!Number.isFinite(number)) return null;
  return {
    r: (number >> 16) & 255,
    g: (number >> 8) & 255,
    b: number & 255,
  };
}

function brandColor(value) {
  const rgb = rgbFromHex(value);
  if (!rgb) return null;
  // Preserve the semantic red family before nearest-color quantization.
  if (rgb.r >= rgb.g + 40 && rgb.r >= rgb.b + 40) return "#E30613";
  const palette = [
    ["#FFFFFF", 255, 255, 255],
    ["#E30613", 227, 6, 19],
    ["#1D1B2C", 29, 27, 44],
  ];
  return palette
    .map(([color, r, g, b]) => ({
      color,
      distance: (rgb.r - r) ** 2 + (rgb.g - g) ** 2 + (rgb.b - b) ** 2,
    }))
    .sort((a, b) => a.distance - b.distance)[0].color;
}

const source = fs.readFileSync(inputPath, "utf8");
const svgTag = source.match(/<svg\b([^>]*)>/i)?.[1] ?? "";
const width = attr(svgTag, "width")?.replace(/px$/i, "") ?? "2172";
const height = attr(svgTag, "height")?.replace(/px$/i, "") ?? "724";
const viewBox = attr(svgTag, "viewBox") ?? `0 0 ${width} ${height}`;

let kept = 0;
let sourcePathIndex = 0;
const paths = [...source.matchAll(/<path\b([^>]*)\/?>/gi)]
  .map((match) => {
    sourcePathIndex += 1;
    const attrs = match[1];
    const fill = attr(attrs, "fill");
    const opacity = Number.parseFloat(attr(attrs, "fill-opacity") ?? "1");
    const d = attr(attrs, "d");
    if (!d || !Number.isFinite(opacity) || opacity < minimumOpacity) return null;
    // Path 111 is the raster-traced registered mark; replace it below.
    if (sourcePathIndex === 111) return null;
    const color = brandColor(fill);
    if (!color) return null;
    kept += 1;
    return `<path fill="${color}" d="${d}"/>`;
  })
  .filter(Boolean)
  .join("\n");

const repairs = [
  // The traced O contains internal raster-like scratches. Replace only that glyph.
  `<path fill="#E30613" fill-rule="evenodd" d="M1274 78A30 29 0 1 1 1274 136A30 29 0 1 1 1274 78ZM1274 91A16 16 0 1 0 1274 123A16 16 0 1 0 1274 91Z"/>`,
  // Rebuild the incomplete registered-mark geometry as a closed vector mark.
  `<circle cx="1475" cy="123" r="10" fill="none" stroke="#FFFFFF" stroke-width="2"/>`,
  `<path fill="#FFFFFF" d="M1471 117H1476A4 4 0 0 1 1476 125H1471V117ZM1473 119V123H1476A2 2 0 0 0 1476 119H1473ZM1476 124L1481 130H1478L1473 124Z"/>`,
].join("\n");

const cleaned = [
  `<?xml version="1.0" encoding="UTF-8"?>`,
  `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="${viewBox}" role="img">`,
  paths,
  repairs,
  `</svg>`,
  "",
].join("\n");

fs.writeFileSync(outputPath, cleaned, "utf8");
console.log(`logo.svg -> logo_limpio.svg: ${kept} significant paths, threshold ${minimumOpacity}`);
