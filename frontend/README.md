# AUTOINTEL frontend
React + Vite + Tailwind CSS v4, Framer Motion, Lucide, Recharts, React Router, Axios.
See the README in the project root for setup. In short: `npm install`, then `npm run dev` (backend must run on port 8000).

`src/` layout: `pages/` (About, Auth, NotFound, `app/` pages), `layouts/` (MainLayout, AppLayout), `components/`
(shared UI; `app/ui.jsx` has Panel, DataTable, Modal, ConfirmationDialog, LoadingSkeleton, EmptyState),
`context/` (Theme, Auth, Toast), `services/` (`api.js` Axios client, `endpoints.js` all API calls),
`hooks/`, `styles/` (design tokens and 5 themes), `animations/`, `utils/`.
