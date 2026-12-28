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
 * The server is running.
 */
export const zGetHealthResponse = zHealthResponse;
