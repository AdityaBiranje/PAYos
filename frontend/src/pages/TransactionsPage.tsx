import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { transactionApi } from '../api/transactionApi';
import { PaymentRail, TransactionStatus } from '../types';
import { RailBadge, StatusBadge } from '../components/Badge';
import { Search, Filter, RefreshCw, Layers, CheckCircle } from 'lucide-react';

export const TransactionsPage: React.FC = () => {
  const queryClient = useQueryClient();
  const [selectedRail, setSelectedRail] = useState<PaymentRail | ''>('');
  const [selectedStatus, setSelectedStatus] = useState<TransactionStatus | ''>('');
  const [searchAccount, setSearchAccount] = useState<string>('');
  const [achSettledToast, setAchSettledToast] = useState<number | null>(null);

  const { data: transactions = [], isLoading, refetch } = useQuery({
    queryKey: ['transactions', selectedRail, selectedStatus, searchAccount],
    queryFn: () =>
      transactionApi.searchTransactions({
        rail: selectedRail || undefined,
        status: selectedStatus || undefined,
        accountId: searchAccount || undefined,
      }),
    refetchInterval: 5000,
  });

  const achBatchMutation = useMutation({
    mutationFn: transactionApi.triggerAchSettlement,
    onSuccess: (settledIds) => {
      setAchSettledToast(settledIds.length);
      queryClient.invalidateQueries({ queryKey: ['transactions'] });
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
      setTimeout(() => setAchSettledToast(null), 4000);
    },
  });

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-white tracking-tight">Transaction Explorer</h1>
          <p className="text-sm text-slate-400 mt-1">
            Search, filter, and inspect multi-rail payment transactions and settlement states.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={() => achBatchMutation.mutate()}
            disabled={achBatchMutation.isPending}
            className="flex items-center gap-2 px-3.5 py-2 text-xs font-bold text-blue-300 bg-blue-950/60 hover:bg-blue-900/60 border border-blue-800/60 rounded-xl transition disabled:opacity-50"
          >
            <Layers className="w-3.5 h-3.5 text-blue-400" />
            <span>{achBatchMutation.isPending ? 'Clearing ACH Batch...' : 'Trigger ACH Batch Clearing'}</span>
          </button>
          <button
            onClick={() => refetch()}
            className="p-2 text-slate-400 hover:text-slate-200 bg-slate-900 border border-slate-800 rounded-xl transition"
          >
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* ACH Settled Notification */}
      {achSettledToast !== null && (
        <div className="bg-blue-950/60 border border-blue-600/60 text-blue-200 rounded-xl p-3.5 text-xs flex items-center gap-2 animate-fadeIn">
          <CheckCircle className="w-4 h-4 text-blue-400" />
          <span>
            ACH Batch Settlement Run Completed: <strong>{achSettledToast}</strong> pending ACH transaction(s) posted to ledger as SETTLED.
          </span>
        </div>
      )}

      {/* Filter Bar */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 flex flex-wrap items-center gap-4 text-xs">
        <div className="flex items-center gap-2 text-slate-400">
          <Filter className="w-4 h-4 text-emerald-400" />
          <span className="font-bold uppercase font-mono tracking-wider">Filters:</span>
        </div>

        {/* Rail Filter */}
        <select
          value={selectedRail}
          onChange={(e) => setSelectedRail(e.target.value as any)}
          className="bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-slate-200 focus:outline-none focus:border-emerald-500"
        >
          <option value="">All Rails (RTP, ACH, WIRE)</option>
          <option value="RTP">RTP (Instant)</option>
          <option value="ACH">ACH (Batched)</option>
          <option value="WIRE">WIRE (Fedwire)</option>
        </select>

        {/* Status Filter */}
        <select
          value={selectedStatus}
          onChange={(e) => setSelectedStatus(e.target.value as any)}
          className="bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-slate-200 focus:outline-none focus:border-emerald-500"
        >
          <option value="">All Statuses</option>
          <option value="SETTLED">SETTLED</option>
          <option value="PENDING">PENDING</option>
          <option value="PROCESSING">PROCESSING</option>
          <option value="FAILED">FAILED</option>
        </select>

        {(selectedRail || selectedStatus) && (
          <button
            onClick={() => { setSelectedRail(''); setSelectedStatus(''); }}
            className="text-slate-400 hover:text-rose-400 underline font-medium"
          >
            Clear Filters
          </button>
        )}

        <div className="ml-auto text-slate-500 font-mono">
          Showing {transactions.length} transaction(s)
        </div>
      </div>

      {/* Table */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl overflow-hidden shadow-sm">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950/80 text-slate-400 uppercase font-mono text-[10px] border-b border-slate-800">
              <tr>
                <th className="py-3.5 px-4">Transaction ID / Key</th>
                <th className="py-3.5 px-4">Type</th>
                <th className="py-3.5 px-4">Origin &rarr; Beneficiary</th>
                <th className="py-3.5 px-4">Payment Rail</th>
                <th className="py-3.5 px-4">Amount</th>
                <th className="py-3.5 px-4">Status</th>
                <th className="py-3.5 px-4">Initiated</th>
                <th className="py-3.5 px-4">Settled At</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {isLoading ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-500">
                    Loading transactions from ledger...
                  </td>
                </tr>
              ) : transactions.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-500">
                    No transactions found matching criteria.
                  </td>
                </tr>
              ) : (
                transactions.map((tx) => (
                  <tr key={tx.id} className="hover:bg-slate-800/20 transition">
                    <td className="py-3.5 px-4 font-mono">
                      <div className="text-slate-200 font-medium">{tx.id.substring(0, 8)}...</div>
                      <div className="text-[10px] text-slate-500">{tx.requestKey}</div>
                    </td>
                    <td className="py-3.5 px-4 font-mono font-bold text-slate-400">
                      {tx.type}
                    </td>
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-1.5 font-mono">
                        <span className="text-slate-200">{tx.fromAccountNumber || 'Deposit/Ext'}</span>
                        <span className="text-slate-600">&rarr;</span>
                        <span className="text-slate-200">{tx.toAccountNumber || 'Withdraw/Ext'}</span>
                      </div>
                    </td>
                    <td className="py-3.5 px-4">
                      <RailBadge rail={tx.rail} />
                    </td>
                    <td className="py-3.5 px-4 font-mono font-bold text-white text-sm">
                      ${Number(tx.amount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} <span className="text-xs font-normal text-slate-400">{tx.currency}</span>
                    </td>
                    <td className="py-3.5 px-4">
                      <StatusBadge status={tx.status} />
                    </td>
                    <td className="py-3.5 px-4 text-slate-400">
                      {new Date(tx.createdAt).toLocaleTimeString()}
                    </td>
                    <td className="py-3.5 px-4 text-slate-400">
                      {tx.settledAt ? new Date(tx.settledAt).toLocaleTimeString() : <span className="text-slate-600">—</span>}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
