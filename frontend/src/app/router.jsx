import { loadStudentHome } from "../features/student/catalog/loadStudentHome";
import { pages } from "../features/admin/navigation";
import { apiClient } from "../lib/apiClient";
import {
  createBrowserRouter,
  useRouteError,
  Outlet,
  ScrollRestoration,
  Link,
} from "react-router-dom";
import { StudentLayout } from "../layouts/StudentLayout";
import { StudentHome } from "../features/student/catalog/StudentHome";
import { ContactPage } from "../features/student/guide/ContactPage";
import { HoursPage } from "../features/student/guide/HoursPage";
import {loadLogin,requireSession} from "../features/auth/session";

function Root() {
  return (
    <>
      <Outlet />
      <ScrollRestoration />
    </>
  );
}
function loadExample(file) {
  return async ({ request }) => {
    return apiClient(file, { signal: request.signal });
  };
}
function LoadError() {
  return (
    <main>
      <p role="alert">화면을 불러오지 못했습니다. 새로고침해 주세요.</p>
    </main>
  );
}
function AuthLoadError() {
  const error = useRouteError();
  return (
    <main className="narrow">
      <p role="alert">{error?.message || "로그인 상태를 확인할 수 없어요."}</p>
      <button onClick={() => window.location.reload()}>다시 조회</button>
    </main>
  );
}
function NotFound() {
  return (
    <main className="narrow">
      <h1>페이지를 찾을 수 없습니다</h1>
      <Link to="/">학생 홈으로</Link>
    </main>
  );
}
const adminPages = {};
export const router = createBrowserRouter([
  {
    Component: Root,
    children: [
      {
        Component: StudentLayout,
        loader: loadStudentHome,
        ErrorBoundary: LoadError,
        children: [
          { index: true, Component: StudentHome },
          { path: "apply", lazy: async () => ({ Component: (await import("../features/student/application/ApplicationPage")).ApplicationPage }) },
          { path: "guide", lazy: async () => ({ Component: (await import("../features/student/guide/GuidePage")).GuidePage }) },
          { path: "hours", Component: HoursPage },
          { path: "contact", Component: ContactPage },
        ],
      },
      {
        path: "admin",
        loader: requireSession,
        // 관리자 메뉴를 이동할 때 변경된 세션 권한을 상단과 하위 화면에 반영한다.
        shouldRevalidate: ({ currentUrl, nextUrl, defaultShouldRevalidate }) =>
          currentUrl.pathname !== nextUrl.pathname || defaultShouldRevalidate,
        ErrorBoundary: AuthLoadError,
        lazy: async () => ({
          Component: (await import("../layouts/AdminLayout")).AdminLayout,
        }),
        children: [
          {
            index: true,
            handle: { title: pages.overview },
            lazy: async () => {
              const screen = await import("../features/admin/dashboard/DashboardPage");
              return { Component: screen.DashboardPage, loader: screen.loadDashboard, ErrorBoundary: screen.DashboardError };
            },
          },
          {
            path: "loans",
            handle: { title: pages.loans },
            lazy: async () => {
              const [screen, api] = await Promise.all([
                import("../features/admin/loans/LoansPage"),
                import("../features/admin/loans/processing"),
              ]);
              return {
                Component: screen.LoansPage,
                loader: api.loadProcessing,
                ErrorBoundary: screen.ProcessingError,
              };
            },
          },
          {
            path: "people",
            handle: { title: pages.people },
            lazy: async () => {
              const screen = await import("../features/admin/borrowers/BorrowersPage");
              return { Component: screen.BorrowersPage, loader: screen.loadBorrowers, action: screen.changeBorrower, ErrorBoundary: screen.LoadError };
            },
          },
          {
            path: "requests",
            handle: { title: pages.requests },
            lazy: async () => {
              const screen = await import("../features/admin/requests/RequestsPage");
              return { Component: screen.RequestsPage, loader: screen.loadHistory };
            },
          },
          {
            path: "audit",
            handle: { title: pages.audit },
            lazy: async () => {
              const [screen, api] = await Promise.all([
                import("../features/admin/operations/AuditPage"),
                import("../features/admin/operations/auditApi"),
              ]);
              return {
                Component: screen.AuditPage,
                loader: api.loadAudit,
                ErrorBoundary: screen.AuditError,
              };
            },
          },
          {
            path: "stock",
            handle: { title: pages.stock },
            lazy: async () => {
              const screen = await import("../features/admin/inventory/StockPage");
              return { Component: screen.StockPage, loader: screen.loadInventory, action: screen.inventoryAction, ErrorBoundary: screen.LoadError };
            },
          },
          {
            path: "stats",
            handle: { title: pages.stats },
            lazy: async () => {
              const [screen, api] = await Promise.all([
                import("../features/admin/statistics/StatsPage"),
                import("../features/admin/statistics/loadStats"),
              ]);
              return {
                Component: screen.StatsPage,
                loader: api.loadStats,
                ErrorBoundary: screen.StatsError,
              };
            },
          },
          {
            path: "settings",
            handle: { title: pages.settings },
            lazy: async () => {
              const [screen, api] = await Promise.all([
                import("../features/admin/operations/SettingsPage"),
                import("../features/admin/operations/policy"),
              ]);
              return {
                Component: screen.SettingsPage,
                loader: api.loadSettings,
                action: api.changeSettings,
                ErrorBoundary: screen.SettingsError,
              };
            },
          },
          {
            path: "staff",
            handle: { title: pages.staff },
            lazy: async () => {
              const screen = await import("../features/admin/operations/StaffPage");
              return { Component: screen.StaffPage, loader: screen.loadStaff, ErrorBoundary: screen.StaffError };
            },
          },
          {
            path: "duty",
            handle: { title: pages.duty },
            lazy: async () => {
              const screen = await import("../features/admin/duty/DutyPage");
              return { Component: screen.DutyPage, loader: screen.loadMonth };
            },
          },
          {
            id: "admin-examples",
            loader: loadExample("/__mocks/admin.json"),
            ErrorBoundary: LoadError,
            children: Object.entries(adminPages).map(([key, lazy]) => ({
              ...(key === "overview" ? { index: true } : { path: key }),
              lazy,
              handle: { title: pages[key] },
            })),
          },
        ],
      },
      { path: "admin/login", lazy: async () => ({ Component: (await import("../features/auth/LoginPage")).LoginPage }), loader: loadLogin, ErrorBoundary: AuthLoadError },
      { path: "*", Component: NotFound },
    ],
  },
]);
