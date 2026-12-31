import { Row } from './models';

/** Reads a small CSV with a header and quoted fields (RFC 4180) into rows. */
export function parseCsv(text: string): Row[] {
  const lines: string[][] = [[]];
  let field = '';
  let quoted = false;
  const push = () => { lines.at(-1)!.push(field); field = ''; };
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c !== '"') field += c;
      else if (text[i + 1] === '"') { field += '"'; i++; } else quoted = false;
    } else if (c === '"') quoted = true;
    else if (c === ',') push();
    else if (c === '\n') { push(); lines.push([]); } else if (c !== '\r') field += c;
  }
  push();
  const [header, ...records] = lines.filter((line) => line.length > 1 || line[0] !== '');
  return records.map((record) => Object.fromEntries((header ?? []).map((name, i) => [name, record[i] ?? ''])));
}
