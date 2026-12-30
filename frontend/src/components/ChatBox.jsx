import { useState } from "react";
import { MessageCircle, X } from "lucide-react";
import { chatApi } from "../lib/endpoints.js";
import { useAction } from "../lib/useAction.js";
import { ErrorNote, Spinner } from "./ui.jsx";

/** Floating FAQ assistant. Each question is answered on its own; no history is sent. */
export default function ChatBox() {
  const [open, setOpen] = useState(false);
  const [question, setQuestion] = useState("");
  const [messages, setMessages] = useState([]);

  const ask = useAction(async (text) => {
    const reply = await chatApi.ask(text);
    setMessages((m) => [...m, { question: text, ...reply }]);
    setQuestion("");
  });

  function onSubmit(e) {
    e.preventDefault();
    if (question.trim() && !ask.loading) ask.run(question.trim());
  }

  return (
    <div className="chat">
      {open && (
        <section className="chat-panel" aria-label="FAQ assistant">
          <div className="chat-log" aria-live="polite">
            <p className="sub">Ask about booking, seats, cancellation or baggage.</p>
            {messages.map((m, i) => (
              <div key={i}>
                <p className="chat-q">{m.question}</p>
                <p>{m.answer}</p>
                {m.sources.length > 0 && <p className="sub">From: {m.sources.join("; ")}</p>}
              </div>
            ))}
            {ask.loading && <Spinner label="Thinking" />}
          </div>
          <ErrorNote message={ask.error} />
          <form className="chat-form" onSubmit={onSubmit}>
            <input aria-label="Your question" maxLength={500} value={question}
                   onChange={(e) => setQuestion(e.target.value)} />
            <button className="btn btn-primary" disabled={ask.loading}>Ask</button>
          </form>
        </section>
      )}
      <button type="button" className="btn btn-primary" aria-expanded={open} onClick={() => setOpen(!open)}>
        {open ? <X size={16} aria-hidden="true" /> : <MessageCircle size={16} aria-hidden="true" />}
        {open ? "Close help" : "Help"}
      </button>
    </div>
  );
}
