export interface ArchivedSourceFile {
  path: string;
  sizeBytes: number;
  lines: number;
  sha256: string;
  content: string;
}

export interface RovelaSourceBundle {
  projectName: string;
  applicationId: string;
  developerCredit: string;
  zipFilename: string;
  zipPath: string;
  zipSizeBytes: number;
  zipSha256: string;
  fileCount: number;
  totalSourceBytes: number;
  files: ArchivedSourceFile[];
}

export type FileCategory =
  | 'Semua'
  | 'Konfigurasi & CI'
  | 'Manifest & Resource'
  | 'Data & Backup'
  | 'Domain Keuangan'
  | 'UI Compose'
  | 'Pengujian';

export const FILE_CATEGORIES: FileCategory[] = [
  'Semua',
  'Konfigurasi & CI',
  'Manifest & Resource',
  'Data & Backup',
  'Domain Keuangan',
  'UI Compose',
  'Pengujian',
];

const PATCH_BADGE_MAP: Record<string, string> = {
  'app/src/main/java/com/silentdt/rovela/data/repository/LocalRovelaRepository.kt': 'DEF-01',
  'app/src/main/AndroidManifest.xml': 'DEF-02 · LAUNCHER',
  '.github/workflows/android-ci.yml': 'DEF-03',
  'app/src/main/java/com/silentdt/rovela/data/backup/RovelaBackupManager.kt': 'DEF-04',
  'app/src/androidTest/java/com/silentdt/rovela/RovelaComposeUiTest.kt': 'DEF-05',
  'app/src/main/java/com/silentdt/rovela/data/local/entity/Entities.kt': 'DEF-06',
  'app/src/androidTest/java/com/silentdt/rovela/RovelaInstrumentedTest.kt': '6 Instrumented Tests',
  'app/src/test/java/com/silentdt/rovela/AndroidManifestLauncherTest.kt': 'Launcher Test',
};

export function getPatchBadge(filePath: string): string | null {
  return PATCH_BADGE_MAP[filePath] ?? null;
}

export function categorizeFile(filePath: string): Exclude<FileCategory, 'Semua'> {
  if (filePath.includes('/androidTest/') || filePath.includes('/test/')) {
    return 'Pengujian';
  }
  if (filePath.includes('/domain/finance/')) {
    return 'Domain Keuangan';
  }
  if (filePath.includes('/data/')) {
    return 'Data & Backup';
  }
  if (
    filePath.includes('/ui/') ||
    filePath.endsWith('MainActivity.kt') ||
    filePath.endsWith('RovelaApplication.kt')
  ) {
    return 'UI Compose';
  }
  if (filePath.endsWith('AndroidManifest.xml') || filePath.includes('/res/')) {
    return 'Manifest & Resource';
  }
  return 'Konfigurasi & CI';
}

export function filterSourceFiles(
  files: ArchivedSourceFile[],
  category: FileCategory,
  query: string,
): ArchivedSourceFile[] {
  const normalizedQuery = query.trim().toLowerCase();
  return files.filter((file) => {
    const matchesCategory = category === 'Semua' || categorizeFile(file.path) === category;
    if (!matchesCategory) return false;
    if (!normalizedQuery) return true;
    const badge = getPatchBadge(file.path)?.toLowerCase() ?? '';
    return file.path.toLowerCase().includes(normalizedQuery) || badge.includes(normalizedQuery);
  });
}

export function formatBytes(bytes: number): string {
  if (bytes < 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  return `${(kb / 1024).toFixed(2)} MB`;
}
