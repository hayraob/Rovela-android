import test from 'node:test';
import assert from 'node:assert/strict';
import {
  categorizeFile,
  filterSourceFiles,
  formatBytes,
  getPatchBadge,
  type ArchivedSourceFile,
} from './archiveManifest';

const SAMPLE_FILES: ArchivedSourceFile[] = [
  {
    path: 'app/src/main/java/com/silentdt/rovela/data/repository/LocalRovelaRepository.kt',
    sizeBytes: 22000,
    lines: 520,
    sha256: 'abc',
    content: 'package com.silentdt.rovela.data.repository',
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    sizeBytes: 750,
    lines: 24,
    sha256: 'def',
    content: '<manifest />',
  },
  {
    path: '.github/workflows/android-ci.yml',
    sizeBytes: 5100,
    lines: 165,
    sha256: 'ghi',
    content: 'name: ROVELA Android CI',
  },
  {
    path: 'app/src/androidTest/java/com/silentdt/rovela/RovelaInstrumentedTest.kt',
    sizeBytes: 11200,
    lines: 290,
    sha256: 'jkl',
    content: 'class RovelaInstrumentedTest',
  },
  {
    path: 'app/src/main/java/com/silentdt/rovela/domain/finance/FinancialLedgerEngine.kt',
    sizeBytes: 8400,
    lines: 210,
    sha256: 'mno',
    content: 'object FinancialLedgerEngine',
  },
];

test('categorizeFile classifies Android project paths accurately', () => {
  assert.equal(categorizeFile(SAMPLE_FILES[0].path), 'Data & Backup');
  assert.equal(categorizeFile(SAMPLE_FILES[1].path), 'Manifest & Resource');
  assert.equal(categorizeFile(SAMPLE_FILES[2].path), 'Konfigurasi & CI');
  assert.equal(categorizeFile(SAMPLE_FILES[3].path), 'Pengujian');
  assert.equal(categorizeFile(SAMPLE_FILES[4].path), 'Domain Keuangan');
});

test('getPatchBadge identifies approved DEF-01..DEF-06 and audit test files', () => {
  assert.equal(getPatchBadge(SAMPLE_FILES[0].path), 'DEF-01');
  assert.equal(getPatchBadge(SAMPLE_FILES[1].path), 'DEF-02 · LAUNCHER');
  assert.equal(getPatchBadge(SAMPLE_FILES[2].path), 'DEF-03');
  assert.equal(getPatchBadge(SAMPLE_FILES[3].path), '6 Instrumented Tests');
  assert.equal(
    getPatchBadge('app/src/test/java/com/silentdt/rovela/AndroidManifestLauncherTest.kt'),
    'Launcher Test',
  );
  assert.equal(getPatchBadge(SAMPLE_FILES[4].path), null);
});

test('filterSourceFiles filters by category and search query including patch IDs', () => {
  assert.equal(filterSourceFiles(SAMPLE_FILES, 'Semua', '').length, 5);
  assert.equal(filterSourceFiles(SAMPLE_FILES, 'Pengujian', '').length, 1);
  assert.equal(filterSourceFiles(SAMPLE_FILES, 'Semua', 'DEF-01').length, 1);
  assert.equal(filterSourceFiles(SAMPLE_FILES, 'Semua', 'manifest').length, 1);
  assert.equal(filterSourceFiles(SAMPLE_FILES, 'UI Compose', 'manifest').length, 0);
});

test('formatBytes renders readable sizes', () => {
  assert.equal(formatBytes(0), '0 B');
  assert.equal(formatBytes(512), '512 B');
  assert.equal(formatBytes(1536), '1.5 KB');
  assert.equal(formatBytes(61862), '60.4 KB');
});
