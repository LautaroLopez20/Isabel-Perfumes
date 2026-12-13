import { instagramLink, whatsappLink } from './contact.util';

describe('whatsappLink', () => {
  it('reduces the configured number to digits for wa.me: "54 9 11 5555-5555"', () => {
    // El admin guarda el número con código de país y separadores.
    expect(whatsappLink('54 9 11 5555-5555')).toBe(
      'https://wa.me/5491155555555',
    );
  });

  it('accepts a number with a leading plus and dots', () => {
    expect(whatsappLink('+54.9.11.5555.5555')).toBe(
      'https://wa.me/5491155555555',
    );
  });

  it('respects a full URL already configured as the WhatsApp value', () => {
    expect(whatsappLink('https://wa.me/5491155555555?text=Hola')).toBe(
      'https://wa.me/5491155555555?text=Hola',
    );
  });

  it('returns null for an empty or whitespace-only number so the CTA is hidden', () => {
    expect(whatsappLink('')).toBeNull();
    expect(whatsappLink('   ')).toBeNull();
  });

  it('returns null when the value has no digits at all', () => {
    // Un valor sin dígitos no puede armar un chat: mejor ocultar el CTA.
    expect(whatsappLink('-- sin número --')).toBeNull();
  });
});

describe('instagramLink', () => {
  it('strips the leading @ from the handle and builds the profile URL', () => {
    expect(instagramLink('@isabel.perfumes')).toBe(
      'https://www.instagram.com/isabel.perfumes/',
    );
  });

  it('builds the same URL when the handle has no @', () => {
    expect(instagramLink('isabel.perfumes')).toBe(
      'https://www.instagram.com/isabel.perfumes/',
    );
  });

  it('respects a full URL already configured as the Instagram value', () => {
    expect(instagramLink('https://www.instagram.com/isabel.perfumes/')).toBe(
      'https://www.instagram.com/isabel.perfumes/',
    );
  });

  it('returns null for an empty or whitespace-only handle so the CTA is hidden', () => {
    expect(instagramLink('')).toBeNull();
    expect(instagramLink('   ')).toBeNull();
  });

  it('returns null when only @ characters are configured', () => {
    expect(instagramLink('@')).toBeNull();
  });
});
