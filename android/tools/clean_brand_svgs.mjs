import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const androidRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const resourceDir = path.resolve(process.argv[2] ?? path.join(androidRoot, "assets/source"));

const assets = [
  {
    input: "cuarto-circulo.svg",
    output: "cuarto-circulo_limpio.svg",
    keepDark: false,
    minimumOpacity: 0.8,
    regularizeQuarter: true,
  },
  {
    input: "logo.svg",
    output: "logo_limpio.svg",
    keepDark: true,
    minimumOpacity: 0.72,
  },
  {
    input: "logo.svg",
    output: "logo_limpio_corregido.svg",
    keepDark: true,
    minimumOpacity: 0.5,
    quantizeAll: true,
  },
];

function attr(attrs, name) {
  const match = attrs.match(new RegExp(`${name}=["']([^"']*)["']`, "i"));
  return match ? match[1] : null;
}

function hexColor(value) {
  if (!value || value === "none" || !value.startsWith("#")) return null;
  let hex = value.slice(1);
  if (hex.length === 3) hex = hex.split("").map((c) => c + c).join("");
  if (hex.length !== 6) return null;
  const number = Number.parseInt(hex, 16);
  if (Number.isNaN(number)) return null;
  return {
    r: (number >> 16) & 255,
    g: (number >> 8) & 255,
    b: number & 255,
  };
}

function classifyColor(value, keepDark) {
  const rgb = hexColor(value);
  if (!rgb) return null;
  const max = Math.max(rgb.r, rgb.g, rgb.b);
  const min = Math.min(rgb.r, rgb.g, rgb.b);
  const saturation = max === 0 ? 0 : (max - min) / max;

  if (rgb.r > 135 && rgb.r > rgb.g * 1.35 && rgb.r > rgb.b * 1.35) {
    return rgb.r < 185 ? "#A10F1A" : "#E30613";
  }
  if (rgb.r > 180 && rgb.g > 170 && rgb.b > 170 && saturation < 0.2) {
    return "#FFFFFF";
  }
  if (keepDark && max < 105) {
    return "#1D1B2C";
  }
  return null;
}

function nearestBrandColor(value) {
  const rgb = hexColor(value);
  if (!rgb) return null;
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

function cleanAsset(asset) {
  const inputPath = path.join(resourceDir, asset.input);
  const outputPath = path.join(resourceDir, asset.output);
  const source = fs.readFileSync(inputPath, "utf8");
  const svgTag = source.match(/<svg\b([^>]*)>/i)?.[1] ?? "";
  const width = attr(svgTag, "width")?.replace(/px$/i, "") ?? "100";
  const height = attr(svgTag, "height")?.replace(/px$/i, "") ?? "100";
  const viewBox = attr(svgTag, "viewBox") ?? `0 0 ${width} ${height}`;

  if (asset.regularizeQuarter) {
    const circleSize = "252";
    const circleViewBox = "0 0 252 252";
    const quarterPaths = [
      `<path fill="#E30613" d="M0 0H194A194 194 0 0 1 0 194Z"/>`,
      `<path fill="#A10F1A" d="M194 0H210A210 210 0 0 1 0 210V194A194 194 0 0 0 194 0Z"/>`,
      `<path fill="#E30613" d="M210 0H242A242 242 0 0 1 0 242V210A210 210 0 0 0 210 0Z"/>`,
      `<path fill="#FFFFFF" d="M242 0H252A252 252 0 0 1 0 252V242A242 242 0 0 0 242 0Z"/>`,
      `<path fill="none" stroke="#FFFFFF" stroke-width="7" stroke-linecap="round" stroke-dasharray="13 17" d="M226 0A226 226 0 0 1 0 226"/>`,
    ].join("\n");
    const cleaned = [
      `<?xml version="1.0" encoding="UTF-8"?>`,
      `<svg xmlns="http://www.w3.org/2000/svg" width="${circleSize}" height="${circleSize}" viewBox="${circleViewBox}" role="img">`,
      quarterPaths,
      `</svg>`,
      "",
    ].join("\n");
    fs.writeFileSync(outputPath, cleaned, "utf8");
    console.log(`${asset.input} -> ${asset.output}: regularized geometric quarter`);
    return;
  }

  let kept = 0;
  const paths = [...source.matchAll(/<path\b([^>]*)\/?\s*>/gi)]
    .map((match) => {
      const attrs = match[1];
      const fill = attr(attrs, "fill");
      const opacity = Number.parseFloat(attr(attrs, "fill-opacity") ?? "1");
      const d = attr(attrs, "d");
      if (!d || !Number.isFinite(opacity) || opacity < asset.minimumOpacity) return null;
      const normalized = asset.quantizeAll
        ? nearestBrandColor(fill)
        : classifyColor(fill, asset.keepDark);
      if (!normalized) return null;
      kept += 1;
      return `<path fill="${normalized}" d="${d}"/>`;
    })
    .filter(Boolean)
    .join("\n");

  const cleaned = [
    `<?xml version="1.0" encoding="UTF-8"?>`,
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="${viewBox}" role="img">`,
    paths,
    `</svg>`,
    "",
  ].join("\n");
  fs.writeFileSync(outputPath, cleaned, "utf8");
  console.log(`${asset.input} -> ${asset.output}: ${kept} solid paths`);
}

for (const asset of assets) cleanAsset(asset);
