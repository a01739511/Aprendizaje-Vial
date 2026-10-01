import assert from "node:assert/strict";
import { mkdtemp, mkdir, rm, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";

import { validateMarkdownTree } from "./validate_markdown.mjs";

test("detecta un anchor local ausente", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-red-"));
  try {
    await mkdir(join(root, "docs"));
    await writeFile(
      join(root, "README.md"),
      "[Contrato](docs/contract.md#missing-anchor)\n",
      "utf8"
    );
    await writeFile(join(root, "docs", "contract.md"), "# Contrato\n", "utf8");

    const report = await validateMarkdownTree(root);

    assert.equal(report.errors.length, 1);
    assert.match(report.errors[0], /missing-anchor/);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("detecta un archivo local ausente", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-missing-"));
  try {
    await writeFile(join(root, "README.md"), "[Contrato](docs/contract.md)\n", "utf8");

    const report = await validateMarkdownTree(root);

    assert.equal(report.errors.length, 1);
    assert.match(report.errors[0], /missing local target/);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("detecta una imagen local ausente", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-image-"));
  try {
    await writeFile(join(root, "README.md"), "![Captura](missing.png)\n", "utf8");

    const report = await validateMarkdownTree(root);

    assert.equal(report.errors.length, 1);
    assert.match(report.errors[0], /missing local target: missing\.png/);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("acepta un destino Markdown interno cuyo nombre empieza con dos puntos", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-dotfile-"));
  try {
    await writeFile(join(root, "README.md"), "[Borrador](<..draft.md>)\n", "utf8");
    await writeFile(join(root, "..draft.md"), "# Borrador\n", "utf8");

    const report = await validateMarkdownTree(root);

    assert.deepEqual(report.errors, []);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("acepta anchors derivados de encabezados con acentos y duplicados", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-anchors-"));
  try {
    await writeFile(
      join(root, "README.md"),
      "[Primero](guide.md#visión-general)\n[Segundo](guide.md#visión-general-1)\n",
      "utf8"
    );
    await writeFile(
      join(root, "guide.md"),
      "# Visión general\n\n## Visión general\n",
      "utf8"
    );

    const report = await validateMarkdownTree(root);

    assert.deepEqual(report.errors, []);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("ignora URLs externas y ejemplos dentro de fences", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-scope-"));
  try {
    await writeFile(
      join(root, "README.md"),
      "[Web](https://example.com/missing)\n\n```md\n[Ejemplo](missing.md)\n```\n",
      "utf8"
    );

    const report = await validateMarkdownTree(root);

    assert.deepEqual(report.errors, []);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test("reconoce anchors de encabezados Setext", async () => {
  const root = await mkdtemp(join(tmpdir(), "android-docs-setext-"));
  try {
    await writeFile(join(root, "README.md"), "[Guía](guide.md#guía)\n", "utf8");
    await writeFile(join(root, "guide.md"), "Guía\n====\n", "utf8");

    const report = await validateMarkdownTree(root);

    assert.deepEqual(report.errors, []);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
