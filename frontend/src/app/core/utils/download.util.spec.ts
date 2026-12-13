import { downloadBlob, filenameFromDisposition } from './download.util';

const originalCreateObjectURL = Object.getOwnPropertyDescriptor(
  URL,
  'createObjectURL',
);
const originalRevokeObjectURL = Object.getOwnPropertyDescriptor(
  URL,
  'revokeObjectURL',
);

describe('downloadBlob', () => {
  const createObjectURL = vi.fn();
  const revokeObjectURL = vi.fn();

  beforeEach(() => {
    createObjectURL.mockReset().mockReturnValue('blob:isabel-export');
    revokeObjectURL.mockReset();
    Object.defineProperty(URL, 'createObjectURL', {
      configurable: true,
      writable: true,
      value: createObjectURL,
    });
    Object.defineProperty(URL, 'revokeObjectURL', {
      configurable: true,
      writable: true,
      value: revokeObjectURL,
    });
  });

  afterEach(() => {
    if (originalCreateObjectURL) {
      Object.defineProperty(URL, 'createObjectURL', originalCreateObjectURL);
    } else {
      Reflect.deleteProperty(URL, 'createObjectURL');
    }
    if (originalRevokeObjectURL) {
      Object.defineProperty(URL, 'revokeObjectURL', originalRevokeObjectURL);
    } else {
      Reflect.deleteProperty(URL, 'revokeObjectURL');
    }
    vi.useRealTimers();
  });

  it('creates a hidden <a download>, clicks it, removes it and revokes the object URL', () => {
    vi.useFakeTimers();
    const blob = new Blob(['id,nombre\n1,Sauvage'], { type: 'text/csv' });
    const clicked: HTMLAnchorElement[] = [];
    let connectedWhenClicked: boolean | undefined;

    const clickSpy = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(function (this: HTMLAnchorElement) {
        clicked.push(this);
        connectedWhenClicked = document.body.contains(this);
      });

    try {
      downloadBlob(blob, 'catalogo-perfumes.csv');

      expect(createObjectURL).toHaveBeenCalledWith(blob);
      expect(clicked).toHaveLength(1);

      const anchor = clicked[0];
      expect(anchor.getAttribute('href')).toBe('blob:isabel-export');
      expect(anchor.getAttribute('download')).toBe('catalogo-perfumes.csv');
      expect(anchor.style.display).toBe('none');
      // El link debe estar en el DOM al momento del click.
      expect(connectedWhenClicked).toBe(true);
      // Y se limpia del DOM después.
      expect(document.body.contains(anchor)).toBe(false);

      // La URL se revoca recién después del click (setTimeout 0).
      expect(revokeObjectURL).not.toHaveBeenCalled();
      vi.runAllTimers();
      expect(revokeObjectURL).toHaveBeenCalledWith('blob:isabel-export');
    } finally {
      clickSpy.mockRestore();
    }
  });
});

describe('filenameFromDisposition', () => {
  it('extracts a quoted filename from the Content-Disposition header', () => {
    expect(
      filenameFromDisposition('attachment; filename="perfumes-2026-12-13.csv"'),
    ).toBe('perfumes-2026-12-13.csv');
  });

  it('extracts an unquoted filename from the Content-Disposition header', () => {
    expect(filenameFromDisposition('attachment; filename=perfumes.csv')).toBe(
      'perfumes.csv',
    );
  });

  it('returns null when there is no header', () => {
    expect(filenameFromDisposition(null)).toBeNull();
    expect(filenameFromDisposition('')).toBeNull();
  });

  it('returns null when the header has no filename', () => {
    expect(filenameFromDisposition('attachment')).toBeNull();
  });
});
