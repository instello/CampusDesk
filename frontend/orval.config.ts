import { defineConfig } from "orval";

const target = process.env.OPENAPI_URL ?? "http://127.0.0.1:8080/v3/api-docs";

export default defineConfig({
  server: {
    input: {
      target,
      filters: { operationIds: ["session", "openWorkspace", "listMyRequests"] },
    },
    output: {
      target: "./src/api/generated/server.ts",
      client: "fetch",
      baseUrl: "",
      override: {
        mutator: { path: "./src/api/server-request.ts", name: "serverRequest" },
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
  campusdesk: {
    input: {
      target,
      // Native EventSource handles reconnects. The JSON mutator consumes response bodies.
      filters: { mode: "exclude", operationIds: ["ticketEvents"] },
    },
    output: {
      target: "./src/api/generated/platform.ts",
      schemas: "./src/api/generated/models",
      client: "react-query",
      httpClient: "fetch",
      baseUrl: "",
      override: {
        mutator: { path: "./src/api/request.ts", name: "apiRequest" },
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
});
