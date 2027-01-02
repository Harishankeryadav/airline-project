import { useState } from "react";
import { Eye, EyeOff, Loader2, LogOut } from "lucide-react";
import { ErrorNote, Field } from "../components/ui.jsx";
import { useAuth } from "../lib/auth.jsx";
import { authApi } from "../lib/endpoints.js";
import { sentenceCase } from "../lib/format.js";
import { useAction } from "../lib/useAction.js";

export default function AuthPage({ navigate }) {
  const { user, notice, clearNotice, signIn, signUp, signOut } = useAuth();
  const initialResetToken = new URLSearchParams(window.location.search).get("resetToken") || "";
  const [mode, setMode] = useState(initialResetToken ? "reset" : "signin");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [resetToken] = useState(initialResetToken);
  const [message, setMessage] = useState("");

  const submit = useAction(async () => {
    setMessage("");
    if (mode === "signup") {
      await signUp(email.trim(), password);
      navigate("search");
    } else if (mode === "signin") {
      await signIn(email.trim(), password);
      navigate("search");
    } else if (mode === "forgot") {
      const result = await authApi.forgotPassword(email.trim());
      setMessage(result?.message || "If an account exists for that email, a reset link has been sent.");
    } else {
      if (password !== confirmPassword) throw new Error("Passwords do not match.");
      const result = await authApi.resetPassword(resetToken, password);
      setMessage(result?.message || "Password reset successfully. You can now sign in.");
      setPassword("");
      setConfirmPassword("");
      setMode("signin");
      window.history.replaceState({}, "", window.location.pathname + "#/account");
    }
  });

  if (user) {
    const endsAt = new Date(user.exp * 1000).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
    return (
      <div className="panel narrow">
        <h1 className="page-title">Your account</h1>
        <dl className="facts">
          <dt>Email</dt><dd className="mono">{user.email}</dd>
          <dt>Access</dt><dd>{user.roles.length ? user.roles.map(sentenceCase).join(", ") : "None"}</dd>
          <dt>Signed in until</dt><dd className="mono">{endsAt}</dd>
        </dl>
        <button className="btn btn-ghost" onClick={signOut}><LogOut size={14} aria-hidden="true" /> Sign out</button>
      </div>
    );
  }

  const title = mode === "signin" ? "Sign in" : mode === "signup" ? "Create an account"
    : mode === "forgot" ? "Forgot password" : "Reset password";

  return (
    <div className="panel narrow">
      <h1 className="page-title">{title}</h1>
      {notice && (
        <div className="note note-warn" role="status">
          <span>{notice}</span>
          <button type="button" className="link-btn" onClick={clearNotice}>Dismiss</button>
        </div>
      )}
      {(mode === "signin" || mode === "signup") && (
        <div className="segmented" role="tablist" aria-label="Account">
          <button type="button" role="tab" aria-selected={mode === "signin"} onClick={() => { setMode("signin"); setMessage(""); }}>Sign in</button>
          <button type="button" role="tab" aria-selected={mode === "signup"} onClick={() => { setMode("signup"); setMessage(""); }}>Create account</button>
        </div>
      )}
      <form onSubmit={(e) => { e.preventDefault(); submit.run(); }}>
        {(mode !== "reset") && (
          <Field label="Email">
            <input type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)}
                   placeholder="you@example.com" />
          </Field>
        )}
        {(mode === "signin" || mode === "signup" || mode === "reset") && (
          <div className="field">
            <label className="field-label" htmlFor="auth-password">{mode === "reset" ? "New password" : "Password"}</label>
            <div className="password-input">
              <input id="auth-password" type={showPassword ? "text" : "password"} required
                     minLength={mode === "signin" ? undefined : 8} maxLength={72}
                     autoComplete={mode === "signin" ? "current-password" : "new-password"}
                     value={password} onChange={(e) => setPassword(e.target.value)} />
              <button type="button" className="icon-btn password-toggle"
                      aria-label={showPassword ? "Hide password" : "Show password"} aria-pressed={showPassword}
                      onClick={() => setShowPassword((visible) => !visible)}>
                {showPassword ? <EyeOff size={17} aria-hidden="true" /> : <Eye size={17} aria-hidden="true" />}
              </button>
            </div>
            {mode !== "signin" && <span className="field-hint">8 to 72 characters.</span>}
          </div>
        )}
        {mode === "reset" && (
          <Field label="Confirm new password">
            <input type="password" required minLength={8} maxLength={72} autoComplete="new-password"
                   value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} />
          </Field>
        )}
        <button className="btn btn-primary wide" disabled={submit.loading}>
          {submit.loading && <Loader2 size={15} className="spin" aria-hidden="true" />}
          {mode === "signin" ? "Sign in" : mode === "signup" ? "Create account"
            : mode === "forgot" ? "Send reset link" : "Reset password"}
        </button>
      </form>
      <ErrorNote message={submit.error} />
      {message && <p className="note note-ok" role="status">{message}</p>}
      {mode === "signin" && <p className="panel-desc auth-help"><button type="button" className="link-btn" onClick={() => { setMode("forgot"); setMessage(""); }}>Forgot password?</button></p>}
      {(mode === "forgot" || mode === "reset") && (
        <p className="panel-desc auth-help"><button type="button" className="link-btn" onClick={() => { setMode("signin"); setMessage(""); }}>Back to sign in</button></p>
      )}
      {mode === "signup" && (
        <p className="panel-desc">New accounts are customer accounts. An administrator can grant more access later.</p>
      )}
    </div>
  );
}
