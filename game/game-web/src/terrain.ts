/** Terrain kept across states: the server sends it once per connection and again only when it changes. */
import type { MatchState } from './types';

/** The state with the terrain it was sent with, or the last known terrain when the server left it out. */
export function withTerrain(state: MatchState, last: string[] | undefined): MatchState {
  return state.terrain !== undefined || last === undefined ? state : { ...state, terrain: last };
}
