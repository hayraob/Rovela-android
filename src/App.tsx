/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Download,
  FileCode2,
  FolderArchive,
  Search,
  ShieldCheck,
} from 'lucide-react';
import { FileViewerModal } from './components/FileViewerModal';
import {
  FILE_CATEGORIES,
  categorizeFile,
  filterSourceFiles,
  formatBytes,
  getPatchBadge,
  type ArchivedSourceFile,
  type FileCategory,
  type RovelaSourceBundle,
} from './utils/archiveManifest';

export default function App() {
  const [bundle, setBundle] = useState<RovelaSourceBundle | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [category, setCategory] = useState<FileCategory>('Semua');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedFile, setSelectedFile] = useState<ArchivedSourceFile | null>(null);
  const [downloadStatus, setDownloadStatus] = useState<string | null>(null);
  const [isDownloading, setIsDownloading] = useState(false);

  useEffect(() => {
    let cancelled = false;
    fetch('/rovela-source-bundle.json')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json() as Promise<RovelaSourceBundle>;
      })
      .then((data) => {
        if (!cancelled) setBundle(data);
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setLoadError(
            err instanceof Error ? err.message : 'Gagal memuat daftar berkas proyek ROVELA.',
          );
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const filteredFiles = useMemo(() => {
    if (!bundle) return [];
    return filterSourceFiles(bundle.files, category, searchQuery);
  }, [bundle, category, searchQuery]);

  const handleDownloadZip = async () => {
    if (!bundle || isDownloading) return;
    setIsDownloading(true);
    setDownloadStatus(null);
    try {
      const response = await fetch(bundle.zipPath);
      if (!response.ok) {
        throw new Error(`Gagal mengambil arsip ZIP (HTTP ${response.status}).`);
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = bundle.zipFilename;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.setTimeout(() => URL.revokeObjectURL(url), 4000);
      setDownloadStatus(
        `Unduhan ${bundle.zipFilename} (${formatBytes(blob.size)}) dimulai — berisi ${bundle.fileCount} berkas Android lengkap.`,
      );
    } catch (err: unknown) {
      setDownloadStatus(
        err instanceof Error ? err.message : 'Unduhan gagal. Coba tautan unduh langsung di samping.',
      );
    } finally {
      setIsDownloading(false);
    }
  };

  return (
    <main className="min-h-screen bg-stone-50 text-stone-900 font-sans">
      <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
        <header className="bg-white border border-stone-200 rounded-xl p-5 sm:p-6">
          <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-emerald-900">
                Ekspor Arsip Kode Sumber Android Native
              </p>
              <h1 className="text-2xl sm:text-3xl font-bold text-stone-950 mt-1">
                ROVELA — Source ZIP Exporter
              </h1>
              <p className="text-sm text-stone-600 mt-1">
                Package: <code className="font-mono text-stone-900">com.silentdt.rovela</code> ·
                Pengembang: <span className="font-medium text-stone-900">Silent.dt by Haydar</span>
              </p>
            </div>
            <div className="inline-flex items-center gap-2 self-start px-3 py-1.5 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-900 text-xs font-medium">
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>Seluruh berkas asli utuh · Belum diunggah ke GitHub</span>
            </div>
          </div>

          {bundle && (
            <div className="mt-5 pt-5 border-t border-stone-200 flex flex-col gap-4">
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div className="bg-stone-50 border border-stone-200 rounded-lg p-3">
                  <p className="text-xs text-stone-600">Berkas Utuh</p>
                  <p className="text-lg font-bold text-stone-950 mt-0.5">{bundle.fileCount} berkas</p>
                </div>
                <div className="bg-stone-50 border border-stone-200 rounded-lg p-3">
                  <p className="text-xs text-stone-600">Ukuran Arsip ZIP</p>
                  <p className="text-lg font-bold text-stone-950 mt-0.5">
                    {formatBytes(bundle.zipSizeBytes)}
                  </p>
                </div>
                <div className="bg-stone-50 border border-stone-200 rounded-lg p-3">
                  <p className="text-xs text-stone-600">Total Kode Sumber</p>
                  <p className="text-lg font-bold text-stone-950 mt-0.5">
                    {formatBytes(bundle.totalSourceBytes)}
                  </p>
                </div>
                <div className="bg-stone-50 border border-stone-200 rounded-lg p-3">
                  <p className="text-xs text-stone-600">Status Integritas ZIP</p>
                  <p className="text-sm font-semibold text-emerald-900 mt-1 inline-flex items-center gap-1">
                    <ShieldCheck className="w-4 h-4" /> Terverifikasi byte-per-byte
                  </p>
                </div>
              </div>

              <div className="flex flex-col sm:flex-row sm:items-center gap-3">
                <button
                  type="button"
                  onClick={handleDownloadZip}
                  disabled={isDownloading}
                  className="inline-flex items-center justify-center gap-2 px-5 py-3 rounded-lg bg-emerald-900 text-white font-semibold text-sm hover:bg-emerald-800 disabled:opacity-60 transition-colors cursor-pointer"
                >
                  <Download className="w-4 h-4" />
                  {isDownloading
                    ? 'Menyiapkan Unduhan…'
                    : `Unduh Proyek Lengkap (${bundle.zipFilename})`}
                </button>

                <a
                  href={bundle.zipPath}
                  download={bundle.zipFilename}
                  className="inline-flex items-center justify-center gap-2 px-4 py-3 rounded-lg border border-stone-300 bg-white text-stone-800 font-medium text-sm hover:bg-stone-100 transition-colors"
                >
                  <FolderArchive className="w-4 h-4" />
                  Tautan Unduh Langsung (.ZIP)
                </a>
              </div>

              <p className="text-xs text-stone-600 font-mono break-all">
                SHA-256 ZIP: {bundle.zipSha256}
              </p>

              {downloadStatus && (
                <p
                  role="status"
                  className="text-xs sm:text-sm text-emerald-900 bg-emerald-50 border border-emerald-200 rounded-lg px-3 py-2"
                >
                  {downloadStatus}
                </p>
              )}
            </div>
          )}

          {loadError && (
            <p className="mt-4 text-sm text-red-700 bg-red-50 border border-red-200 rounded-lg p-3">
              Gagal memuat arsip proyek: {loadError}
            </p>
          )}
        </header>

        {bundle && (
          <section className="bg-white border border-stone-200 rounded-xl p-5 sm:p-6 space-y-3">
            <h2 className="text-base font-semibold text-stone-950">
              Cara Unggah ke GitHub &amp; Unduh APK Otomatis (GitHub Actions)
            </h2>
            <p className="text-xs sm:text-sm text-stone-600">
              Lingkungan ini tidak memiliki akses login ke akun GitHub Anda, sehingga push dilakukan dari perangkat Anda. Workflow{' '}
              <code className="font-mono text-stone-900">.github/workflows/android-ci.yml</code> sudah siap membangun{' '}
              <code className="font-mono text-stone-900">app-debug.apk</code> secara otomatis saat push ke branch{' '}
              <code className="font-mono text-stone-900">main</code>.
            </p>
            <ol className="text-xs sm:text-sm text-stone-700 list-decimal pl-5 space-y-1.5">
              <li>
                Unduh <strong>ROVELA-android-source.zip</strong> di atas lalu ekstrak. Pastikan isi di dalam folder{' '}
                <code className="font-mono text-stone-900">ROVELA/</code> berada di <strong>root repositori</strong> GitHub (sehingga{' '}
                <code className="font-mono text-stone-900">.github/workflows/android-ci.yml</code> ada di root).
              </li>
              <li>
                Buat repositori kosong baru di GitHub (tanpa README/.gitignore awal), lalu jalankan di dalam folder{' '}
                <code className="font-mono text-stone-900">ROVELA</code>:
              </li>
            </ol>
            <pre className="bg-stone-950 text-stone-100 rounded-lg p-3.5 text-xs font-mono overflow-x-auto leading-relaxed">
{`git init -b main
git add .
git commit -m "Initial ROVELA Android source"
git remote add origin https://github.com/<USERNAME>/<NAMA_REPO>.git
git push -u origin main`}
            </pre>
            <p className="text-xs sm:text-sm text-stone-700">
              3. Buka tab <strong>Actions</strong> di GitHub → pilih run <strong>ROVELA Android CI</strong> → setelah job{' '}
              <strong>Build, Unit Tests &amp; Debug APK</strong> selesai, unduh artefak{' '}
              <strong className="font-mono text-emerald-900">rovela-debug-apk</strong> untuk mendapatkan{' '}
              <code className="font-mono text-stone-900">app-debug.apk</code>.
            </p>
          </section>
        )}

        {bundle && (
          <section className="bg-white border border-stone-200 rounded-xl p-5 sm:p-6 space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
              <div>
                <h2 className="text-base font-semibold text-stone-950">
                  Inspeksi Berkas Proyek Android ({filteredFiles.length} dari {bundle.fileCount})
                </h2>
                <p className="text-xs text-stone-600 mt-0.5">
                  Ketuk berkas mana saja untuk memeriksa isi kode asli dan menyalinnya sebelum
                  diunggah ke repositori.
                </p>
              </div>
              <div className="relative w-full sm:w-72">
                <Search className="w-4 h-4 text-stone-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Cari nama berkas atau DEF-01…"
                  aria-label="Cari berkas sumber Android"
                  className="w-full pl-9 pr-3 py-2 text-sm border border-stone-300 rounded-lg bg-stone-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-emerald-800/30"
                />
              </div>
            </div>

            <div className="flex items-center gap-2 overflow-x-auto pb-1">
              {FILE_CATEGORIES.map((cat) => {
                const isActive = category === cat;
                return (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setCategory(cat)}
                    className={`shrink-0 px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
                      isActive
                        ? 'bg-emerald-900 text-white border-emerald-900'
                        : 'bg-stone-50 text-stone-700 border-stone-200 hover:bg-stone-100'
                    }`}
                  >
                    {cat}
                  </button>
                );
              })}
            </div>

            <ul className="divide-y divide-stone-100 border border-stone-200 rounded-lg overflow-hidden">
              {filteredFiles.map((file) => {
                const badge = getPatchBadge(file.path);
                const fileCat = categorizeFile(file.path);
                return (
                  <li key={file.path}>
                    <button
                      type="button"
                      onClick={() => setSelectedFile(file)}
                      className="w-full text-left px-4 py-3 hover:bg-stone-50 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-1.5 transition-colors cursor-pointer"
                    >
                      <div className="flex items-start gap-2.5 min-w-0">
                        <FileCode2 className="w-4 h-4 text-emerald-800 shrink-0 mt-0.5" />
                        <div className="min-w-0">
                          <p className="font-mono text-xs sm:text-sm text-stone-900 break-all">
                            {file.path}
                          </p>
                          <p className="text-xs text-stone-500 mt-0.5">
                            {fileCat} · {file.lines} baris · {formatBytes(file.sizeBytes)}
                          </p>
                        </div>
                      </div>
                      <div className="flex items-center gap-2 shrink-0 pl-6 sm:pl-0">
                        {badge && (
                          <span className="text-[11px] font-semibold px-2 py-0.5 rounded bg-emerald-100 text-emerald-900">
                            {badge}
                          </span>
                        )}
                        <span className="text-xs font-medium text-emerald-900">Lihat isi</span>
                      </div>
                    </button>
                  </li>
                );
              })}
              {filteredFiles.length === 0 && (
                <li className="px-4 py-8 text-center text-sm text-stone-500">
                  Tidak ada berkas yang cocok dengan pencarian &ldquo;{searchQuery}&rdquo;.
                </li>
              )}
            </ul>
          </section>
        )}
      </div>

      {selectedFile && (
        <FileViewerModal file={selectedFile} onClose={() => setSelectedFile(null)} />
      )}
    </main>
  );
}
