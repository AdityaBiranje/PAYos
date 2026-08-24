import React from 'react';
import { PaymentRail, TransactionStatus, LedgerEntryType, AnomalySeverity } from '../types';

export const RailBadge: React.FC<{ rail: PaymentRail }> = ({ rail }) => {
  const styles: Record<PaymentRail, string> = {
    RTP: 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20',
    ACH: 'bg-blue-500/10 text-blue-400 border-blue-500/20',
    WIRE: 'bg-amber-500/10 text-amber-400 border-amber-500/20',
  };

  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold border ${styles[rail] || 'bg-slate-800 text-slate-300'}`}>
      {rail}
    </span>
  );
};

export const StatusBadge: React.FC<{ status: TransactionStatus }> = ({ status }) => {
  const styles: Record<TransactionStatus, string> = {
    SETTLED: 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20',
    PENDING: 'bg-yellow-500/10 text-yellow-400 border-yellow-500/20',
    PROCESSING: 'bg-blue-500/10 text-blue-400 border-blue-500/20',
    FAILED: 'bg-rose-500/10 text-rose-400 border-rose-500/20',
    REJECTED: 'bg-rose-500/10 text-rose-400 border-rose-500/20',
  };

  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium border ${styles[status] || 'bg-slate-800 text-slate-300'}`}>
      <span className={`w-1.5 h-1.5 rounded-full mr-1.5 ${status === 'SETTLED' ? 'bg-emerald-400' : status === 'PENDING' ? 'bg-yellow-400' : status === 'PROCESSING' ? 'bg-blue-400' : 'bg-rose-400'}`}></span>
      {status}
    </span>
  );
};

export const EntryBadge: React.FC<{ type: LedgerEntryType }> = ({ type }) => {
  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-bold font-mono ${
      type === 'DEBIT' ? 'bg-rose-500/10 text-rose-400 border border-rose-500/20' : 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20'
    }`}>
      {type}
    </span>
  );
};

export const SeverityBadge: React.FC<{ severity: AnomalySeverity }> = ({ severity }) => {
  const styles: Record<AnomalySeverity, string> = {
    HIGH: 'bg-rose-500/15 text-rose-400 border-rose-500/30 font-semibold',
    MEDIUM: 'bg-amber-500/15 text-amber-400 border-amber-500/30',
    LOW: 'bg-slate-800 text-slate-400 border-slate-700',
  };

  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded-md text-xs border ${styles[severity] || styles.LOW}`}>
      {severity}
    </span>
  );
};
