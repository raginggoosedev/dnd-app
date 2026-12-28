// Generated from api/openapi.yaml by `mise run generate:client`. Do not edit.

export type ClientOptions = {
    baseUrl: `${string}://${string}` | (string & {});
};

/**
 * The server's status and current time.
 */
export type HealthResponse = {
    /**
     * Always `ok` when the server can respond.
     */
    status: 'ok';
    /**
     * Server time when the response was generated (ISO 8601).
     */
    time: string;
};

export type GetHealthData = {
    body?: never;
    path?: never;
    query?: never;
    url: '/health';
};

export type GetHealthResponses = {
    /**
     * The server is running.
     */
    200: HealthResponse;
};

export type GetHealthResponse = GetHealthResponses[keyof GetHealthResponses];
