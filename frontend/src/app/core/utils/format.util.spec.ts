import { formatArs } from './format.util';

describe('formatArs', () => {
  it('formats 15000 ARS as $15.000, the price format defined in SPEC', () => {
    // SPEC/AGENTS: los precios en ARS se muestran como "$15.000" (sin centavos).
    expect(formatArs(15000)).toBe('$15.000');
  });

  it('formats large prices with thousands separators: 1250000 -> $1.250.000', () => {
    expect(formatArs(1250000)).toBe('$1.250.000');
  });
});
