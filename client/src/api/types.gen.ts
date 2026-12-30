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

/**
 * The account of the authenticated user.
 */
export type CurrentUserResponse = {
    /**
     * The user's username.
     */
    username: string;
    /**
     * The user's email address.
     */
    email: string;
    /**
     * When the user last logged in.
     */
    lastLoginAt: string;
    /**
     * When the account was created.
     */
    createdAt: string;
};

/**
 * A newly-issued access token.
 */
export type RefreshTokenResponse = {
    /**
     * A short-lived JWT access token, for the Authorization header.
     */
    accessToken: string;
    /**
     * Seconds until the access token expires.
     */
    expiresIn: number;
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

export type GetCurrentUserData = {
    body?: never;
    path?: never;
    query?: never;
    url: '/api/v1/me';
};

export type GetCurrentUserErrors = {
    /**
     * The access token is missing, invalid or expired.
     */
    401: unknown;
};

export type GetCurrentUserResponses = {
    /**
     * The current user's account.
     */
    200: CurrentUserResponse;
};

export type GetCurrentUserResponse = GetCurrentUserResponses[keyof GetCurrentUserResponses];

export type RefreshAccessTokenData = {
    body?: never;
    path?: never;
    query?: never;
    url: '/api/v1/auth/refresh';
};

export type RefreshAccessTokenErrors = {
    /**
     * The refresh token is missing, invalid or expired.
     */
    401: unknown;
};

export type RefreshAccessTokenResponses = {
    /**
     * A new access token.
     */
    200: RefreshTokenResponse;
};

export type RefreshAccessTokenResponse = RefreshAccessTokenResponses[keyof RefreshAccessTokenResponses];
