import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import ChatBox from "../components/ChatBox.jsx";
import { fail, mockGateway, ok } from "./helpers.js";

async function ask(text) {
  const user = userEvent.setup();
  render(<ChatBox />);
  await user.click(screen.getByRole("button", { name: "Help" }));
  await user.type(screen.getByLabelText("Your question"), text);
  await user.click(screen.getByRole("button", { name: "Ask" }));
}

describe("ChatBox", () => {
  it("sends the question and shows the answer with its source", async () => {
    const calls = mockGateway({
      "POST /chatbotservice/api/v1/chat": () => ok({ answer: "Open My bookings.", sources: ["Cancelling"] }),
    });
    await ask("How do I cancel?");
    expect(await screen.findByText("Open My bookings.")).toBeInTheDocument();
    expect(screen.getByText("From: Cancelling")).toBeInTheDocument();
    expect(calls[0].body).toEqual({ question: "How do I cancel?" });
  });

  it("shows why it could not answer and keeps the question", async () => {
    mockGateway({
      "POST /chatbotservice/api/v1/chat": () => fail(503, "Service unavailable", "The assistant is unavailable right now"),
    });
    await ask("Hello");
    expect(await screen.findByRole("alert")).toHaveTextContent("unavailable right now");
    expect(screen.getByLabelText("Your question")).toHaveValue("Hello");
  });
});
