// Generated from api/openapi.yaml by `mise run generate:client`. Do not edit.

import * as z from 'zod';

import type { Client, ClientMeta, Options as Options2, RequestResult, TDataShape } from './client';
import { client } from './client.gen';
import type { CreateCampaignData, CreateCampaignErrors, CreateCampaignResponses, DeleteCampaignByIdData, DeleteCampaignByIdErrors, DeleteCampaignByIdResponses, GetCampaignByIdData, GetCampaignByIdErrors, GetCampaignByIdResponses, GetHealthData, GetHealthResponses } from './types.gen';
import { zCreateCampaignBody, zCreateCampaignResponse, zDeleteCampaignByIdPath, zDeleteCampaignByIdResponse, zGetCampaignByIdPath, zGetCampaignByIdResponse, zGetHealthResponse } from './zod.gen';

export type Options<TData extends TDataShape = TDataShape, ThrowOnError extends boolean = boolean, TResponse = unknown> = Options2<TData, ThrowOnError, TResponse> & {
    /**
     * You can provide a client instance returned by `createClient()` instead of
     * individual options. This might be also useful if you want to implement a
     * custom client.
     */
    client?: Client;
    /**
     * You can pass arbitrary values through the `meta` object. This can be
     * used to access values that aren't defined as part of the SDK function.
     */
    meta?: keyof ClientMeta extends never ? Record<string, unknown> : ClientMeta;
};

/**
 * Check that the server is up
 *
 * Returns 200 whenever the server can handle requests.
 */
export const getHealth = <ThrowOnError extends boolean = false>(options?: Options<GetHealthData, ThrowOnError>): RequestResult<GetHealthResponses, unknown, ThrowOnError> => (options?.client ?? client).get<GetHealthResponses, unknown, ThrowOnError>({
    requestValidator: async (data) => await z.object({
        body: z.never().optional(),
        path: z.never().optional(),
        query: z.never().optional()
    }).parseAsync(data),
    responseValidator: async (data) => await zGetHealthResponse.parseAsync(data),
    url: '/health',
    ...options
});

/**
 * Create a campaign
 *
 * Creates a campaign owned by the user the access token belongs to.
 */
export const createCampaign = <ThrowOnError extends boolean = false>(options: Options<CreateCampaignData, ThrowOnError>): RequestResult<CreateCampaignResponses, CreateCampaignErrors, ThrowOnError> => (options.client ?? client).post<CreateCampaignResponses, CreateCampaignErrors, ThrowOnError>({
    requestValidator: async (data) => await z.object({
        body: zCreateCampaignBody,
        path: z.never().optional(),
        query: z.never().optional()
    }).parseAsync(data),
    responseValidator: async (data) => await zCreateCampaignResponse.parseAsync(data),
    security: [{ scheme: 'bearer', type: 'http' }],
    url: '/api/v1/campaigns',
    ...options,
    headers: {
        'Content-Type': 'application/json',
        ...options.headers
    }
});

/**
 * Delete a campaign
 *
 * Deletes the campaign with the specified ID. Only the campaign's owner can delete it.
 */
export const deleteCampaignById = <ThrowOnError extends boolean = false>(options: Options<DeleteCampaignByIdData, ThrowOnError>): RequestResult<DeleteCampaignByIdResponses, DeleteCampaignByIdErrors, ThrowOnError> => (options.client ?? client).delete<DeleteCampaignByIdResponses, DeleteCampaignByIdErrors, ThrowOnError>({
    requestValidator: async (data) => await z.object({
        body: z.never().optional(),
        path: zDeleteCampaignByIdPath,
        query: z.never().optional()
    }).parseAsync(data),
    responseValidator: async (data) => await zDeleteCampaignByIdResponse.parseAsync(data),
    security: [{ scheme: 'bearer', type: 'http' }],
    url: '/api/v1/campaigns/{id}',
    ...options
});

/**
 * Get campaign by ID
 *
 * Returns 200 if a campaign with the specified ID exists, returns 404 otherwise.
 */
export const getCampaignById = <ThrowOnError extends boolean = false>(options: Options<GetCampaignByIdData, ThrowOnError>): RequestResult<GetCampaignByIdResponses, GetCampaignByIdErrors, ThrowOnError> => (options.client ?? client).get<GetCampaignByIdResponses, GetCampaignByIdErrors, ThrowOnError>({
    requestValidator: async (data) => await z.object({
        body: z.never().optional(),
        path: zGetCampaignByIdPath,
        query: z.never().optional()
    }).parseAsync(data),
    responseValidator: async (data) => await zGetCampaignByIdResponse.parseAsync(data),
    url: '/api/v1/campaigns/{id}',
    ...options
});
