import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router-dom";
import { router } from "./app/router";
import { migrateProfile } from "./features/student/application/readProfile";

migrateProfile();
createRoot(document.getElementById("root")).render(
  <RouterProvider router={router} />,
);
