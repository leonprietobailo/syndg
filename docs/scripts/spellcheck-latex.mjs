#!/usr/bin/env node
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';

const scriptDir = dirname(fileURLToPath(import.meta.url));
const rootDir = resolve(scriptDir, '..');
const inputFile = process.argv[2] ?? 'plantilla.tex';
const language = process.env.LT_LANGUAGE ?? 'es';
const maxResults = Number.parseInt(process.env.LT_MAX_RESULTS ?? '200', 10);
const disabledRules = process.env.LT_DISABLE ?? 'WHITESPACE_RULE,PHRASE_REPETITION,INCORRECT_SPACES';
const jarPath = process.env.LANGUAGETOOL_JAR
  ?? join(rootDir, 'tools', 'LanguageTool-6.6', 'languagetool-commandline.jar');
const dictionaryPath = process.env.LT_WORDS ?? join(rootDir, '.languagetool-words.txt');

function run(command, args, options = {}) {
  const result = spawnSync(command, args, {
    cwd: rootDir,
    encoding: 'utf8',
    ...options,
  });

  if (result.error) {
    throw result.error;
  }

  return result;
}

function fail(message) {
  console.error(message);
  process.exit(1);
}

function lineAndColumn(text, offset) {
  const prefix = text.slice(0, offset);
  const lines = prefix.split('\n');
  return {
    line: lines.length,
    column: lines[lines.length - 1].length + 1,
  };
}

function loadDictionary(path) {
  try {
    return new Set(
      readFileSync(path, 'utf8')
        .split(/\r?\n/)
        .map((word) => word.trim())
        .filter((word) => word && !word.startsWith('#'))
    );
  } catch {
    return new Set();
  }
}

function isIgnored(match, text, dictionary) {
  const matchedText = text.slice(match.offset, match.offset + match.length);
  const words = matchedText.match(/[\p{L}\p{N}_+-]+/gu) ?? [];
  const normalizedMatchedText = matchedText.trim().toLowerCase();

  if (
    (match.rule?.id === 'DIACRITICS_OTHERS' && normalizedMatchedText === 'valida')
    || (match.rule?.id === 'AGREEMENT_DET_GN' && normalizedMatchedText === 'al agente')
    || (match.rule?.id === 'NUMERO_DE_SG_PL' && normalizedMatchedText === 'iteración')
    || (match.rule?.id === 'COMMA_MARCADOR_DISCURSIVO' && normalizedMatchedText === 'lugar')
    || (match.rule?.id === 'NOUN_PLURAL2' && normalizedMatchedText === 'operación')
  ) {
    return true;
  }

  if (
    match.rule?.id === 'MORFOLOGIK_RULE_ES'
    && (/[_]/.test(matchedText) || /[a-z][A-Z]/.test(matchedText) || /^[A-Z0-9]{2,}$/.test(matchedText.trim()))
  ) {
    return true;
  }

  if (words.length > 0 && words.every((word) => dictionary.has(word) || dictionary.has(word.toLowerCase()))) {
    return true;
  }

  return false;
}

function stripEnglishAbstract(plainText) {
  if (!language.startsWith('es')) {
    return plainText;
  }

  return plainText.replace(/\nAbstract\n[\s\S]*?\nKeywords:[^\n]*(?:\n|$)/, '\n');
}

function selectTextForLanguage(plainText) {
  if (language.startsWith('en')) {
    const match = plainText.match(/\nAbstract\n([\s\S]*?\nKeywords:[^\n]*)(?:\n|$)/);
    return match ? `Abstract\n${match[1]}\n` : plainText;
  }

  return stripEnglishAbstract(plainText);
}

function stripNoisyLines(plainText) {
  return plainText
    .split('\n')
    .filter((line) => {
      const trimmed = line.trim();
      if (!trimmed) {
        return true;
      }

      if (/ {3,}/.test(line)) {
        return false;
      }

      if (/^[-:|=]{2,}$/.test(trimmed)) {
        return false;
      }

      if (/^(mvn|npm|curl|java|cd|export|docker|git)\b/.test(trimmed)) {
        return false;
      }

      return true;
    })
    .join('\n');
}

const inputPath = join(rootDir, inputFile);
try {
  readFileSync(jarPath);
} catch {
  fail(`LanguageTool no encontrado en: ${jarPath}`);
}

try {
  readFileSync(inputPath);
} catch {
  fail(`No existe el fichero LaTeX: ${inputPath}`);
}

const pandoc = run('pandoc', [
  '-f',
  'latex',
  '-t',
  'plain',
  '--citeproc',
  '--metadata',
  'suppress-bibliography=true',
  inputFile,
]);
if (pandoc.status !== 0) {
  fail(pandoc.stderr || 'pandoc no pudo extraer texto desde LaTeX.');
}

const text = stripNoisyLines(selectTextForLanguage(pandoc.stdout))
  .replace(/^\[image\]\n+/gm, '')
  .replace(/[ \t]+$/gm, '')
  .replace(/\n{3,}/g, '\n\n');

const tempDir = mkdtempSync(join(tmpdir(), 'tfe-lt-'));
const textPath = join(tempDir, `${inputFile.replaceAll('/', '_')}.txt`);
writeFileSync(textPath, text, 'utf8');

const lt = run('java', [
  '-jar',
  jarPath,
  '--encoding',
  'utf-8',
  '--language',
  language,
  '--disable',
  disabledRules,
  '--clean-overlapping',
  '--json',
  textPath,
]);

rmSync(tempDir, { recursive: true, force: true });

if (lt.status !== 0) {
  fail(lt.stderr || lt.stdout || 'LanguageTool terminó con error.');
}

const firstJsonChar = lt.stdout.indexOf('{');
if (firstJsonChar === -1) {
  fail(`No se pudo leer la salida JSON de LanguageTool:\n${lt.stdout}`);
}

const result = JSON.parse(lt.stdout.slice(firstJsonChar));
const dictionary = loadDictionary(dictionaryPath);
const matches = result.matches.filter((match) => !isIgnored(match, text, dictionary));

if (matches.length === 0) {
  console.log(`Sin incidencias para ${inputFile} (${language}).`);
  process.exit(0);
}

console.log(`Incidencias encontradas en ${inputFile} (${language}): ${matches.length}\n`);

for (const [index, match] of matches.slice(0, maxResults).entries()) {
  const { line, column } = lineAndColumn(text, match.offset);
  const matchedText = text.slice(match.offset, match.offset + match.length);
  const suggestions = match.replacements
    .slice(0, 5)
    .map((replacement) => replacement.value)
    .join(', ');

  console.log(`${index + 1}. Línea ${line}, columna ${column}: ${match.message}`);
  console.log(`   Texto: ${matchedText}`);
  if (suggestions) {
    console.log(`   Sugerencias: ${suggestions}`);
  }
  console.log(`   Regla: ${match.rule.id}\n`);
}

if (matches.length > maxResults) {
  console.log(`Mostrando ${maxResults} de ${matches.length}. Sube LT_MAX_RESULTS para ver más.`);
}

process.exit(1);
