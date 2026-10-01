import { readFile, readdir } from "node:fs/promises";
import { existsSync, statSync } from "node:fs";
import { fileURLToPath, pathToFileURL } from "node:url";
import { dirname, extname, isAbsolute, relative, resolve, sep } from "node:path";

const IGNORED_DIRECTORIES = new Set([".git", ".gradle", "build", "node_modules"]);
const MARKDOWN_EXTENSION = ".md";

/**
 * Validates every Markdown file below root, including local file targets and
 * heading anchors. External URLs remain outside this local contract.
 */
export async function validateMarkdownTree(rootDirectory) {
  const root = resolve(rootDirectory);
  const files = await markdownFiles(root);
  const headingsByFile = new Map();
  const errors = [];

  for (const file of files) {
    const source = await readFile(file, "utf8");
    headingsByFile.set(file, headingAnchors(source));
  }

  for (const file of files) {
    const source = await readFile(file, "utf8");
    for (const link of markdownLinks(source)) {
      const target = parseTarget(link.target);
      if (isExternalTarget(target.path)) continue;

      const targetFile = target.path
        ? resolve(dirname(file), target.path)
        : file;
      if (!isInsideRoot(root, targetFile)) {
        errors.push(formatError(root, file, link.line, `local link escapes root: ${link.target}`));
        continue;
      }
      if (!existsSync(targetFile) || !statSync(targetFile).isFile()) {
        errors.push(formatError(root, file, link.line, `missing local target: ${link.target}`));
        continue;
      }
      if (target.anchor && extname(targetFile).toLowerCase() === MARKDOWN_EXTENSION) {
        const anchors = headingsByFile.get(targetFile) ?? new Set();
        if (!anchors.has(target.anchor)) {
          errors.push(formatError(root, file, link.line, `missing anchor "${target.anchor}" in ${relativeDisplay(root, targetFile)}`));
        }
      }
    }
  }

  return {
    root,
    files: files.map((file) => relativeDisplay(root, file)),
    errors
  };
}

async function markdownFiles(directory) {
  const entries = await readdir(directory, { withFileTypes: true });
  const files = [];
  for (const entry of entries.sort((a, b) => a.name.localeCompare(b.name))) {
    if (entry.isDirectory()) {
      if (!IGNORED_DIRECTORIES.has(entry.name)) {
        files.push(...await markdownFiles(resolve(directory, entry.name)));
      }
    } else if (entry.isFile() && extname(entry.name).toLowerCase() === MARKDOWN_EXTENSION) {
      files.push(resolve(directory, entry.name));
    }
  }
  return files;
}

function markdownLinks(source) {
  const links = [];
  const lines = source.split(/\r?\n/);
  let inFence = false;
  for (const [index, line] of lines.entries()) {
    if (/^\s*(```|~~~)/.test(line)) {
      inFence = !inFence;
      continue;
    }
    if (!inFence) {
      const pattern = /!?\[[^\]]*\]\((<[^>]+>|[^)\s]+)(?:\s+(?:"[^"]*"|'[^']*'))?\)/g;
      for (const match of line.matchAll(pattern)) {
        links.push({ target: match[1], line: index + 1 });
      }
    }
  }
  return links;
}

function parseTarget(rawTarget) {
  const unwrapped = rawTarget.startsWith("<") && rawTarget.endsWith(">")
    ? rawTarget.slice(1, -1)
    : rawTarget;
  const hashIndex = unwrapped.indexOf("#");
  const rawPath = hashIndex === -1 ? unwrapped : unwrapped.slice(0, hashIndex);
  const rawAnchor = hashIndex === -1 ? "" : unwrapped.slice(hashIndex + 1);
  return {
    path: decodeUri(rawPath),
    anchor: decodeUri(rawAnchor).toLowerCase()
  };
}

function isExternalTarget(targetPath) {
  return /^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(targetPath);
}

function headingAnchors(source) {
  const anchors = new Set();
  const counts = new Map();
  const addAnchor = (value) => {
    const base = slugify(value);
    if (!base) return;
    const count = counts.get(base) ?? 0;
    anchors.add(count === 0 ? base : `${base}-${count}`);
    counts.set(base, count + 1);
  };
  const lines = source.split(/\r?\n/);
  let inFence = false;
  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index];
    if (/^\s*(```|~~~)/.test(line)) {
      inFence = !inFence;
      continue;
    }
    if (inFence) continue;
    const match = line.match(/^ {0,3}#{1,6}\s+(.+?)\s*#*\s*$/);
    if (match) {
      addAnchor(match[1]);
      continue;
    }
    if (
      line.trim() &&
      index + 1 < lines.length &&
      /^\s*(?:=+|-+)\s*$/.test(lines[index + 1])
    ) {
      addAnchor(line.trim());
    }
    for (const anchor of line.matchAll(/<a\s+[^>]*id=["']([^"']+)["'][^>]*>/gi)) {
      anchors.add(anchor[1].toLowerCase());
    }
  }
  return anchors;
}

function slugify(value) {
  return value
    .replace(/`/g, "")
    .replace(/<[^>]*>/g, "")
    .normalize("NFC")
    .toLowerCase()
    .replace(/[^\p{Letter}\p{Number}\s_-]/gu, "")
    .trim()
    .replace(/\s+/g, "-");
}

function decodeUri(value) {
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}

function isInsideRoot(root, target) {
  const rootRelative = relative(root, target);
  const isParentTraversal = rootRelative === ".." || rootRelative.startsWith(`..${sep}`);
  return rootRelative === "" || (!isParentTraversal && !isAbsolute(rootRelative));
}

function relativeDisplay(root, file) {
  return relative(root, file).replaceAll("\\", "/");
}

function formatError(root, file, line, message) {
  return `${relativeDisplay(root, file)}:${line}: ${message}`;
}

async function main() {
  const root = process.argv[2] ?? resolve(dirname(fileURLToPath(import.meta.url)), "..");
  const report = await validateMarkdownTree(root);
  if (report.errors.length > 0) {
    report.errors.forEach((error) => console.error(`ERROR ${error}`));
    console.error(`Markdown validation failed: ${report.errors.length} error(s) in ${report.files.length} file(s).`);
    process.exitCode = 1;
    return;
  }
  console.log(`Markdown validation passed: ${report.files.length} file(s).`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) {
  await main();
}
