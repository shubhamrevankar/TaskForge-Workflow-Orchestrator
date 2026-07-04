export function formatDate(value?: string) { return value ? new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value)) : "—"; }
export function shortId(value: string) { return `${value.slice(0, 8)}…`; }
export function duration(start?: string, end?: string) { if (!start) return "—"; const ms = new Date(end ?? Date.now()).getTime() - new Date(start).getTime(); return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`; }
