import { apiRequest } from './client';
import type {
  PageResponse,
  PropertyDecision,
  PropertyDecisionRequest,
  PropertyImageResponse,
  PropertyRequest,
  PropertyResponse,
} from './types';

export interface ListPropertiesParams {
  page?: number;
  size?: number;
  sort?: string;
}

export async function listProperties(
  params: ListPropertiesParams = {},
  signal?: AbortSignal,
): Promise<PageResponse<PropertyResponse>> {
  const query = new URLSearchParams();
  if (params.page !== undefined) query.set('page', String(params.page));
  if (params.size !== undefined) query.set('size', String(params.size));
  if (params.sort) query.set('sort', params.sort);
  const qs = query.toString();

  const { data } = await apiRequest<PageResponse<PropertyResponse>>(
    qs ? `/properties?${qs}` : '/properties',
    { method: 'GET', signal },
  );
  return data;
}

export async function getPropertyById(
  id: number,
  signal?: AbortSignal,
): Promise<PropertyResponse> {
  const { data } = await apiRequest<PropertyResponse>(`/properties/${id}`, {
    method: 'GET',
    signal,
  });
  return data;
}

export async function createProperty(
  payload: PropertyRequest,
): Promise<PropertyResponse> {
  const { data } = await apiRequest<PropertyResponse>('/properties', {
    method: 'POST',
    body: payload,
  });
  return data;
}

export async function updateProperty(
  id: number,
  payload: PropertyRequest,
): Promise<PropertyResponse> {
  const { data } = await apiRequest<PropertyResponse>(`/properties/${id}`, {
    method: 'PUT',
    body: payload,
  });
  return data;
}

export async function submitProperty(id: number): Promise<PropertyResponse> {
  const { data } = await apiRequest<PropertyResponse>(
    `/properties/${id}/submit`,
    { method: 'POST' },
  );
  return data;
}

export async function archiveProperty(id: number): Promise<PropertyResponse> {
  const { data } = await apiRequest<PropertyResponse>(
    `/properties/${id}/archive`,
    { method: 'POST' },
  );
  return data;
}

export async function uploadPropertyImage(
  id: number,
  file: File,
): Promise<PropertyImageResponse> {
  const formData = new FormData();
  formData.append('file', file);

  const { data } = await apiRequest<PropertyImageResponse>(
    `/properties/${id}/images`,
    {
      method: 'POST',
      body: formData,
      timeoutMs: 20000,
    },
  );
  return data;
}

export async function decideProperty(
  id: number,
  decision: PropertyDecision,
): Promise<PropertyResponse> {
  const payload: PropertyDecisionRequest = { decision };
  const { data } = await apiRequest<PropertyResponse>(
    `/admin/properties/${id}/decision`,
    {
      method: 'POST',
      body: payload,
    },
  );
  return data;
}
