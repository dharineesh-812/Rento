import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ErrorBoundary } from './components/ErrorBoundary';
import { Layout } from './components/Layout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AccountPage } from './pages/AccountPage';
import { AdminPropertiesPage } from './pages/AdminPropertiesPage';
import { HomePage } from './pages/HomePage';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { OwnerPropertiesPage } from './pages/OwnerPropertiesPage';
import { OwnerPropertyEditorPage } from './pages/OwnerPropertyEditorPage';
import { PropertyDetailPage } from './pages/PropertyDetailPage';
import { RegisterPage } from './pages/RegisterPage';
import { StatusPage } from './pages/StatusPage';

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="properties/:id" element={<PropertyDetailPage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />
        <Route path="status" element={<StatusPage />} />

        <Route
          path="account"
          element={
            <ProtectedRoute>
              <AccountPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="owner/properties"
          element={
            <ProtectedRoute allowedRoles={['OWNER']}>
              <OwnerPropertiesPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="owner/properties/new"
          element={
            <ProtectedRoute allowedRoles={['OWNER']}>
              <OwnerPropertyEditorPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="owner/properties/:id/edit"
          element={
            <ProtectedRoute allowedRoles={['OWNER']}>
              <OwnerPropertyEditorPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="admin/properties"
          element={
            <ProtectedRoute allowedRoles={['ADMIN']}>
              <AdminPropertiesPage />
            </ProtectedRoute>
          }
        />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}

export function App() {
  return (
    <ErrorBoundary>
      <AuthProvider>
        <BrowserRouter>
          <AppRoutes />
        </BrowserRouter>
      </AuthProvider>
    </ErrorBoundary>
  );
}

export default App;
