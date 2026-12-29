import { EventItem } from '../core/models';

const plain = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** Tous les mots doivent être trouvés, sans tenir compte des accents ni des majuscules. */
export function filterEvents(events: EventItem[], text: string, category: string): EventItem[] {
  const words = plain(text).split(/\s+/).filter(Boolean);
  return events.filter((e) => {
    const haystack = plain([e.title, e.location, e.category, e.organizerName].join(' '));
    return (!category || e.category === category) && words.every((w) => haystack.includes(w));
  });
}
