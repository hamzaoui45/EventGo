import { EventItem } from '../core/models';
import { filterEvents } from './filter-events';

const event = (title: string, category: string, location: string) => ({ title, category, location }) as EventItem;
const all = [event('Jazz à Carthage', 'Musique', 'Théâtre romain'), event('Le Bourgeois', 'Théâtre', 'Tunis')];
const titles = (text: string, category = '') => filterEvents(all, text, category).map((e) => e.title);

describe('filterEvents', () => {
  it('ignore accents et majuscules', () => expect(titles('THEATRE')).toHaveLength(2));
  it('exige tous les mots', () => expect(titles('jazz tunis')).toEqual([]));
  it('combine texte et catégorie', () => expect(titles('theatre', 'Musique')).toEqual(['Jazz à Carthage']));
  it('montre tout sans filtre', () => expect(titles('  ')).toHaveLength(2));
});
