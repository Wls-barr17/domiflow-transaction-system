import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath, URL } from 'node:url';

// Headers applied by the dev and preview servers. Mirror them (plus a CSP,
// see README "Deployment") on whatever host serves the production build.
const securityHeaders = {
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=(self), payment=()',
};

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const apiTarget = env.VITE_DEV_API_TARGET || 'http://localhost:8080';
  return {
    plugins: [react()],
    resolve: { alias: { '@': fileURLToPath(new URL('.', import.meta.url)) } },
    server: {
      port: 5173,
      headers: securityHeaders,
      // With VITE_USE_MOCK=false, /api calls are proxied to the Spring Boot API.
      proxy: { '/api': { target: apiTarget, changeOrigin: true } },
    },
    preview: { headers: securityHeaders },
    build: { sourcemap: false, chunkSizeWarningLimit: 700 },
  };
});
