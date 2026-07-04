import type { WorkflowEvent } from "@/lib/types";
import { formatDate } from "@/lib/format";
export function RunTimeline({events}:{events:WorkflowEvent[]}){return <ol className="timeline">{events.map(event=><li key={event.id}><time>{formatDate(event.createdAt)} · #{event.sequenceNumber}</time><strong>{event.eventType.replaceAll("_"," ")}</strong><p>{event.message}</p></li>)}</ol>}
