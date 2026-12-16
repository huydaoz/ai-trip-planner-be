import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const apiTarget = env.API_PROXY_TARGET || "http://localhost:8080";

  return {
    server: {
      proxy: {
        "/api": {
          target: apiTarget,
          changeOrigin: true
        },
        "/v3": {
          target: apiTarget,
          changeOrigin: true
        },
        "/swagger-ui": {
          target: apiTarget,
          changeOrigin: true
        }
      }
    }
  };
});
