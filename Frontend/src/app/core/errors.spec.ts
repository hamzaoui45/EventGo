import { HttpErrorResponse } from '@angular/common/http';
import { messageOf } from './errors';

const http = (status: number, detail?: string) => new HttpErrorResponse({ status, error: detail ? { detail } : null });

describe('messageOf', () => {
  it('reprend le message du service', () => {
    expect(messageOf(http(409, 'Il reste 2 place(s)'))).toBe('Il reste 2 place(s)');
  });
  it('explique une coupure réseau', () => {
    expect(messageOf(http(0))).toContain('réseau');
  });
  it("ne montre jamais une erreur technique", () => {
    expect(messageOf(http(500))).toBe(messageOf(new Error('NullPointer')));
  });
});
