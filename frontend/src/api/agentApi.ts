import { request } from './client';
import { AgentQueryResponse } from '../types';

export const agentApi = {
  queryAgent: (query: string): Promise<AgentQueryResponse> => {
    return request<AgentQueryResponse>('/agent/query', {
      method: 'POST',
      body: JSON.stringify({ query }),
    });
  },
};
