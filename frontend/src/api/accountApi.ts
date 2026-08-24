import { request } from './client';
import { Account, AccountRequest, LedgerEntry, PaginatedResponse } from '../types';

export const accountApi = {
  getAllAccounts: (): Promise<Account[]> => {
    return request<Account[]>('/accounts');
  },

  getAccount: (id: string): Promise<Account> => {
    return request<Account>(`/accounts/${id}`);
  },

  createAccount: (payload: AccountRequest): Promise<Account> => {
    return request<Account>('/accounts', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  getAccountLedger: (
    id: string,
    page: number = 0,
    size: number = 20
  ): Promise<PaginatedResponse<LedgerEntry>> => {
    return request<PaginatedResponse<LedgerEntry>>(
      `/accounts/${id}/ledger?page=${page}&size=${size}&sortBy=createdAt&sortDirection=DESC`
    );
  },
};
