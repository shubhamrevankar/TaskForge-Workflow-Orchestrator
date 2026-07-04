import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { StateBadge } from "./StateBadge";
import { RunTimeline } from "./RunTimeline";

describe("dashboard status components", () => {
  it("renders readable state text with semantic tone", () => {
    render(<StateBadge state="WAITING_FOR_APPROVAL" />);
    expect(screen.getByText("WAITING FOR APPROVAL")).toHaveClass("warn");
  });

  it("renders event sequence and message", () => {
    render(<RunTimeline events={[{ id: "event-1", sequenceNumber: 7, eventType: "STEP_RETRY_SCHEDULED", message: "Retry in 10 seconds", createdAt: "2026-07-04T10:00:00Z" }]} />);
    expect(screen.getByText(/STEP RETRY SCHEDULED/)).toBeInTheDocument();
    expect(screen.getByText("Retry in 10 seconds")).toBeInTheDocument();
    expect(screen.getByText(/#7/)).toBeInTheDocument();
  });
});
