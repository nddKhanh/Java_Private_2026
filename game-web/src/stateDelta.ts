/** Rebuilds a whole state message from the last one and what the server says has changed (StateDelta.java). */
type Fields = Record<string, unknown>;
type Item = Fields & { id: string };
interface FieldPatch { set?: Fields; gone?: string[] }
interface ListPatch { put?: (Item & { '-'?: string[] })[]; gone?: string[] }

export interface StateDelta extends FieldPatch {
  type: 'STATE_DELTA';
  schemaVersion: number;
  revision: number;
  state?: FieldPatch & { lists?: Record<string, ListPatch> };
  queues?: FieldPatch & { cut?: Record<string, number> };
}

/** The last message stays as it is; what has not changed is shared with it. */
export function applyDelta<T extends object>(last: T, delta: StateDelta): T {
  const next = patchFields(last as Fields, delta);
  if (delta.state) {
    const state = patchFields(next.state as Fields, delta.state);
    for (const [name, patch] of Object.entries(delta.state.lists ?? {})) {
      state[name] = patchList(state[name] as Item[], patch);
    }
    next.state = state;
  }
  if (delta.queues) {
    const queues = patchFields(next.queues as Fields, delta.queues);
    for (const [bot, count] of Object.entries(delta.queues.cut ?? {})) {
      queues[bot] = (queues[bot] as unknown[]).slice(count);
    }
    next.queues = queues;
  }
  return next as T;
}

function patchFields(last: Fields, patch: FieldPatch): Fields {
  const next = { ...last, ...patch.set };
  patch.gone?.forEach((name) => delete next[name]);
  return next;
}

function patchList(last: Item[], patch: ListPatch): Item[] {
  const gone = new Set(patch.gone);
  const put = new Map((patch.put ?? []).map((item) => [item.id, item]));
  const next = last.filter((item) => !gone.has(item.id)).map((item) => {
    const change = put.get(item.id);
    if (!change) return item;
    put.delete(item.id);
    const { '-': lost, ...set } = change;
    return patchFields(item, { set, gone: lost }) as Item;
  });
  next.push(...put.values());
  return next;
}
