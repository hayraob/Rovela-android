import { useState } from 'react';
import { Check, Copy, X } from 'lucide-react';
import { formatBytes, getPatchBadge, type ArchivedSourceFile } from '../utils/archiveManifest';

interface FileViewerModalProps {
  file: ArchivedSourceFile;
  onClose: () => void;
}

export function FileViewerModal({ file, onClose }: FileViewerModalProps) {
  const [copied, setCopied] = useState(false);
  const badge = getPatchBadge(file.path);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(file.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = file.content;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand('copy');
      document.body.removeChild(textarea);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-stone-950/60 flex items-center justify-center p-3 sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-label={`Pratinjau berkas ${file.path}`}
    >
      <div className="bg-white border border-stone-200 rounded-xl shadow-xl w-full max-w-4xl max-h-[88vh] flex flex-col overflow-hidden">
        <header className="flex items-start justify-between gap-3 px-4 py-3 border-b border-stone-200 bg-stone-50">
          <div className="min-w-0">
            <div className="flex items-center gap-2 flex-wrap">
              <h2 className="font-mono text-xs sm:text-sm font-semibold text-stone-900 break-all">
                {file.path}
              </h2>
              {badge && (
                <span className="text-[11px] font-semibold px-2 py-0.5 rounded bg-emerald-100 text-emerald-900">
                  {badge}
                </span>
              )}
            </div>
            <p className="text-xs text-stone-600 mt-1">
              {file.lines} baris · {formatBytes(file.sizeBytes)} · SHA-256:{' '}
              <code className="font-mono">{file.sha256.slice(0, 12)}…</code>
            </p>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium bg-emerald-900 text-white hover:bg-emerald-800 transition-colors cursor-pointer"
            >
              {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
              {copied ? 'Tersalin' : 'Salin Isi'}
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Tutup pratinjau berkas"
              className="p-1.5 rounded-lg text-stone-600 hover:bg-stone-200 transition-colors cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </header>

        <div className="flex-1 overflow-auto bg-stone-950 text-stone-100 p-4">
          <pre className="font-mono text-xs leading-relaxed whitespace-pre">
            <code>{file.content}</code>
          </pre>
        </div>
      </div>
    </div>
  );
}
