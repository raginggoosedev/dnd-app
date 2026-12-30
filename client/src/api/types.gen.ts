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
 * A game/campaign.
 */
export type CampaignResponse = {
    /**
     * The campaign's ID.
     */
    id: string;
    /**
     * The campaign's name.
     */
    name: string;
    /**
     * The campaign's description.
     */
    description: string;
    /**
     * When the campaign was created.
     */
    createdAt: string;
    /**
     * When the campaign was last changed.
     */
    updatedAt: string;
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

export type GetCampaignByIdData = {
    body?: never;
    path: {
        /**
         * The campaign's ID.
         */
        id: string;
    };
    query?: never;
    url: '/api/v1/campaigns/{id}';
};

export type GetCampaignByIdErrors = {
    /**
     * No campaign with the specified ID exists.
     */
    404: unknown;
};

export type GetCampaignByIdResponses = {
    /**
     * The campaign.
     */
    200: CampaignResponse;
};

export type GetCampaignByIdResponse = GetCampaignByIdResponses[keyof GetCampaignByIdResponses];
