import { request } from './client';
import { AnomalyFlag } from '../types';

export const anomalyApi = {
  listAnomalies: (openOnly: boolean = false): Promise<AnomalyFlag[]> => {
    return request<AnomalyFlag[]>(`/anomalies?openOnly=${openOnly}`);
  },

  scanAccount: (accountId: string, lookbackHours: number = 24): Promise<AnomalyFlag[]> => {
    return request<AnomalyFlag[]>(`/anomalies/scan/${accountId}?lookbackHours=${lookbackHours}`, {
      method: 'POST',
    });
  },
};
