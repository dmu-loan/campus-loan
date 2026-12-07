import { useNavigate } from "react-router-dom";
import { login } from "./session";
import { useState, useRef } from "react";
import { Brand } from "../../components/Brand";
export function LoginPage() {
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const lock = useRef(false);
  async function submit(event) {
    event.preventDefault();
    if (lock.current) return;
    const fields = new FormData(event.currentTarget);
    lock.current = true;
    setBusy(true);
    setError("");
    try {
      await login(fields.get("username"), fields.get("password"));
      navigate("/admin", { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  return (
    <>
      <header>
        <div className="bar">
          <Brand />
        </div>
      </header>
      <main className="narrow">
        <section className="panel">
          <h1>관리자 로그인</h1>
          <p>총학생회 물품 대여 관리</p>
          <form onSubmit={submit}>
            <label>
              아이디
              <input
                name="username"
                required
                autoComplete="username"
                autoFocus
              />
            </label>
            <label>
              비밀번호
              <input
                type="password"
                name="password"
                autoComplete="current-password"
                required
              />
            </label>
            <button disabled={busy} className="primary wide">
              {busy ? "로그인 중…" : "로그인"}
            </button>
            {error && <p role="alert">{error}</p>}
          </form>
        </section>
      </main>
    </>
  );
}
