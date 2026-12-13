/**
 * Descarga de un Blob como archivo del navegador (export del catálogo).
 * Se usa un <a> temporal con object URL: sin librerías externas.
 */
export function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  anchor.style.display = 'none';
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  // Se libera después del click para no cancelar la descarga en algunos
  // navegadores.
  setTimeout(() => URL.revokeObjectURL(url), 0);
}

/**
 * Extrae el nombre del archivo de un header Content-Disposition.
 * Devuelve null si el header no está o no trae filename.
 */
export function filenameFromDisposition(header: string | null): string | null {
  if (!header) {
    return null;
  }
  const match = /filename="?([^";]+)"?/i.exec(header);
  return match != null ? match[1] : null;
}
