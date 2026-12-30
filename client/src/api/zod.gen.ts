// Generated from api/openapi.yaml by `mise run generate:client`. Do not edit.

import * as z from 'zod';

/**
 * The server's status and current time.
 */
export const zHealthResponse = z.object({
    status: z.enum(['ok']),
    time: z.iso.datetime({ offset: true })
});

/**
 * The account of the authenticated user.
 */
export const zCurrentUserResponse = z.object({
    username: z.string(),
    email: z.string(),
    lastLoginAt: z.iso.datetime({ offset: true }),
    createdAt: z.iso.datetime({ offset: true })
});

/**
 * A newly-issued access token.
 */
export const zRefreshTokenResponse = z.object({
    accessToken: z.string(),
    expiresIn: z.int().gte(1).max(2147483647, { error: 'Invalid value: Expected int32 to be <= 2147483647' })
});

/**
 * The server is running.
 */
export const zGetHealthResponse = zHealthResponse;

/**
 * The current user's account.
 */
export const zGetCurrentUserResponse = zCurrentUserResponse;

/**
 * A new access token.
 */
export const zRefreshAccessTokenResponse = zRefreshTokenResponse;
