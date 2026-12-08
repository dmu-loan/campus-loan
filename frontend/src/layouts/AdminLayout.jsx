import { useEffect, useState } from "react";
import {
  NavLink,
  Outlet,
  useRouteLoaderData,
  useLoaderData,
  useLocation,
  useMatches,
  useNavigate,
} from "react-router-dom";
import { logout } from "../features/auth/session";
import { Brand } from "../components/Brand";
import { Dialog } from "../components/Dialog";
import { Rows } from "../features/admin/components/Rows";
import { adminPath, pages } from "../features/admin/navigation";
import { formatDate as fmt } from "../utils/formatDate";
export function AdminLayout() {
  const data = useRouteLoaderData("admin-examples");
  const navigate = useNavigate();
  const account = useLoaderData();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  async function signOut(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      await logout();
      navigate("/admin/login", { replace: true });
    } catch (err) {
      if (err.status === 401) navigate("/admin/login", { replace: true });
      else setError(err.message);
    } finally {
      setBusy(false);
    }
  }
  const { pathname } = useLocation();
  const title = useMatches().at(-1).handle?.title;
  const [detail, setDetail] = useState(null);
  useEffect(() => setDetail(null), [pathname]);
  return (
    <>
      <header>
        <div className="bar">
          <Brand />
          <div className="inline">
            <span>{account.name || account.username}</span>
            <form onSubmit={signOut}>
              <button disabled={busy}>로그아웃</button>
            </form>
            {error && <p role="alert">{error}</p>}
          </div>
        </div>
      </header>
      <div className="desk">
        <aside data-master={account.role === "MASTER"}>
          <b>운영 관리</b>
          <nav id="tabs">
            {Object.entries(pages).map(([k, v]) => (
              <NavLink
                end
                to={adminPath(k)}
                key={k}
                className={({ isActive }) => (isActive ? "on" : "")}
              >
                {v}
              </NavLink>
            ))}
          </nav>
        </aside>
        <main id="app">
          <div className="sectiontitle">
            <h1>{title}</h1>
            {data && <small>{fmt(data.home.now)} 기준</small>}
          </div>
          <Outlet context={{ data, setDetail, account }} />
        </main>
      </div>
      {detail && (
        <Dialog onClose={() => setDetail(null)}>
          <h2>{detail.title}</h2>
          <Rows rows={detail.rows} />
        </Dialog>
      )}
    </>
  );
}
