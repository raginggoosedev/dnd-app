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
 * The server is running.
 */
export const zGetHealthResponse = zHealthResponse;

/**
 * The current user's account.
 */
export const zGetCurrentUserResponse = zCurrentUserResponse;
