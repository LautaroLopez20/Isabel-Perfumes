/**
 * Enlaces de contacto armados a partir de la config pública.
 *
 * - WhatsApp se guarda como número con código de país
 *   ("54 9 11 5555-5555", ver hint del admin): se reducen a dígitos para
 *   armar wa.me. Si ya viene como URL completa, se respeta tal cual.
 * - Instagram se guarda como usuario sin arroba ("isabel.perfumes").
 *
 * Devuelven null cuando no hay valor usable: el caller debe ocultar el CTA.
 */
export function whatsappLink(whatsapp: string): string | null {
  const value = whatsapp.trim();
  if (!value) {
    return null;
  }
  if (/^https?:\/\//i.test(value)) {
    return value;
  }
  const digits = value.replace(/\D/g, '');
  return digits ? `https://wa.me/${digits}` : null;
}

export function instagramLink(instagram: string): string | null {
  const value = instagram.trim();
  if (!value) {
    return null;
  }
  if (/^https?:\/\//i.test(value)) {
    return value;
  }
  const handle = value.replace(/^@+/, '');
  return handle ? `https://www.instagram.com/${handle}/` : null;
}
