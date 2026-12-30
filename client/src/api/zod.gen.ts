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
 * A campaign to create.
 */
export const zCreateCampaignRequest = z.object({
    name: z.string().min(1).max(100),
    description: z.string()
});

/**
 * A campaign.
 */
export const zCampaignResponse = z.object({
    id: z.uuid(),
    name: z.string().max(100),
    description: z.string(),
    createdAt: z.iso.datetime({ offset: true }),
    updatedAt: z.iso.datetime({ offset: true })
});

/**
 * The server is running.
 */
export const zGetHealthResponse = zHealthResponse;

/**
 * The new campaign.
 */
export const zCreateCampaignBody = zCreateCampaignRequest;

/**
 * The campaign was created.
 */
export const zCreateCampaignResponse = zCampaignResponse;

export const zDeleteCampaignByIdPath = z.object({
    id: z.uuid()
});

/**
 * The campaign was deleted.
 */
export const zDeleteCampaignByIdResponse = z.void();

export const zGetCampaignByIdPath = z.object({
    id: z.uuid()
});

/**
 * The campaign.
 */
export const zGetCampaignByIdResponse = zCampaignResponse;
