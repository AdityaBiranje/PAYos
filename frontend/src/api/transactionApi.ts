import { request } from './client';
import { CreateTransactionRequest, PaymentRail, Transaction, TransactionStatus } from '../types';

export const transactionApi = {
  initiateTransaction: (
    payload: CreateTransactionRequest,
    idempotencyKey?: string
  ): Promise<Transaction> => {
    const key = idempotencyKey || `IDEM-${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;
    return request<Transaction>('/transactions', {
      method: 'POST',
      headers: {
        'Idempotency-Key': key,
      },
      body: JSON.stringify(payload),
    });
  },

  getTransaction: (id: string): Promise<Transaction> => {
    return request<Transaction>(`/transactions/${id}`);
  },

  searchTransactions: (params?: {
    rail?: PaymentRail;
    status?: TransactionStatus;
    accountId?: string;
    fromDate?: string;
    toDate?: string;
    minAmount?: number;
    maxAmount?: number;
  }): Promise<Transaction[]> => {
    const query = new URLSearchParams();
    if (params?.rail) query.set('rail', params.rail);
    if (params?.status) query.set('status', params.status);
    if (params?.accountId) query.set('accountId', params.accountId);
    if (params?.fromDate) query.set('fromDate', params.fromDate);
    if (params?.toDate) query.set('toDate', params.toDate);
    if (params?.minAmount !== undefined) query.set('minAmount', params.minAmount.toString());
    if (params?.maxAmount !== undefined) query.set('maxAmount', params.maxAmount.toString());

    const qs = query.toString();
    return request<Transaction[]>(`/transactions${qs ? `?${qs}` : ''}`);
  },

  triggerAchSettlement: (): Promise<string[]> => {
    return request<string[]>('/transactions/batch/settle-ach', {
      method: 'POST',
    });
  },
};
