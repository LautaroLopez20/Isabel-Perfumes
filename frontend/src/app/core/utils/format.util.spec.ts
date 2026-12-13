import { concentracionLabel, formatArs, generoLabel } from './format.util';

describe('formatArs', () => {
  it('formats 15000 ARS as $15.000, the price format defined in SPEC', () => {
    // SPEC/AGENTS: los precios en ARS se muestran como "$15.000" (sin centavos).
    expect(formatArs(15000)).toBe('$15.000');
  });

  it('formats large prices with thousands separators: 1250000 -> $1.250.000', () => {
    expect(formatArs(1250000)).toBe('$1.250.000');
  });
});

describe('generoLabel', () => {
  it('renders HOMBRE as Hombre', () => {
    expect(generoLabel('HOMBRE')).toBe('Hombre');
  });

  it('renders MUJER as Mujer', () => {
    expect(generoLabel('MUJER')).toBe('Mujer');
  });

  it('renders UNISEX as Unisex', () => {
    expect(generoLabel('UNISEX')).toBe('Unisex');
  });
});

describe('concentracionLabel', () => {
  it('renders EDT as EDT (concentrations keep their acronym)', () => {
    expect(concentracionLabel('EDT')).toBe('EDT');
  });

  it('renders PARFUM as PARFUM', () => {
    expect(concentracionLabel('PARFUM')).toBe('PARFUM');
  });

  it('renders null as an empty string so the field can be hidden', () => {
    // SPEC: concentracion es opcional; sin valor no debe mostrarse "null".
    expect(concentracionLabel(null)).toBe('');
  });
});
