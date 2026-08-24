export type AccountType = 'CHECKING' | 'SAVINGS' | 'VIRTUAL';
export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';
export type PaymentRail = 'ACH' | 'RTP' | 'WIRE';
export type TransactionStatus = 'PENDING' | 'PROCESSING' | 'SETTLED' | 'FAILED' | 'REJECTED';
export type TransactionType = 'TRANSFER' | 'DEPOSIT' | 'WITHDRAWAL';
export type LedgerEntryType = 'DEBIT' | 'CREDIT';
export type AnomalyFlagType = 'VELOCITY' | 'ROUND_TRIP' | 'LARGE_AMOUNT' | 'UNUSUAL_TIME';
export type AnomalySeverity = 'LOW' | 'MEDIUM' | 'HIGH';
export type AnomalyStatus = 'OPEN' | 'REVIEWED' | 'DISMISSED';

export interface Account {
  id: string;
  accountNumber: string;
  ownerName: string;
  accountType: AccountType;
  currency: string;
  balance: number;
  status: AccountStatus;
  createdAt: string;
}

export interface AccountRequest {
  ownerName: string;
  accountType: AccountType;
  currency?: string;
  initialDeposit?: number;
}

export interface Transaction {
  id: string;
  requestKey: string;
  fromAccountId?: string;
  fromAccountNumber?: string;
  toAccountId?: string;
  toAccountNumber?: string;
  amount: number;
  currency: string;
  rail: PaymentRail;
  status: TransactionStatus;
  type: TransactionType;
  createdAt: string;
  settledAt?: string;
  failureReason?: string;
}

export interface CreateTransactionRequest {
  fromAccountId?: string;
  toAccountId?: string;
  amount: number;
  currency?: string;
  rail: PaymentRail;
  type?: TransactionType;
}

export interface LedgerEntry {
  id: string;
  transactionId: string;
  accountId: string;
  accountNumber: string;
  entryType: LedgerEntryType;
  amount: number;
  runningBalance: number;
  createdAt: string;
}

export interface AnomalyFlag {
  id: string;
  transactionId: string;
  flagType: AnomalyFlagType;
  severity: AnomalySeverity;
  reason: string;
  status: AnomalyStatus;
  createdAt: string;
}

export interface AgentQueryRequest {
  query: string;
}

export interface AgentQueryResponse {
  answer: string;
  toolsUsed: string[];
  data: Record<string, any>;
}

export interface PaginatedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  isFirst: boolean;
  isLast: boolean;
}
