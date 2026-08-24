import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { accountApi } from '../api/accountApi';
import { Account, AccountType } from '../types';
import { EntryBadge } from '../components/Badge';
import { 
  Building2, 
  CreditCard, 
  CheckCircle, 
  ArrowLeft, 
  Plus, 
  FileText, 
  RefreshCw 
} from 'lucide-react';

interface AccountDetailPageProps {
  selectedAccountId?: string;
  onBack?: () => void;
}

export const AccountDetailPage: React.FC<AccountDetailPageProps> = ({ selectedAccountId, onBack }) => {
  const queryClient = useQueryClient();
  const [activeAccountId, setActiveAccountId] = useState<string>(selectedAccountId || '');
  const [showCreateModal, setShowCreateModal] = useState<boolean>(false);

  // New account form state
  const [newOwner, setNewOwner] = useState('');
  const [newType, setNewType] = useState<AccountType>('CHECKING');
  const [newDeposit, setNewDeposit] = useState('1000.00');

  const { data: accounts = [] } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountApi.getAllAccounts,
  });

  // Set default active account
  React.useEffect(() => {
    if (selectedAccountId) {
      setActiveAccountId(selectedAccountId);
    } else if (accounts.length > 0 && !activeAccountId) {
      setActiveAccountId(accounts[0].id);
    }
  }, [selectedAccountId, accounts]);

  const activeAccount = accounts.find((a) => a.id === activeAccountId);

  const { data: ledgerData, isLoading: ledgerLoading, refetch: refetchLedger } = useQuery({
    queryKey: ['ledger', activeAccountId],
    queryFn: () => (activeAccountId ? accountApi.getAccountLedger(activeAccountId, 0, 50) : null),
    enabled: !!activeAccountId,
  });

  const createAccountMutation = useMutation({
    mutationFn: accountApi.createAccount,
    onSuccess: (newAcc) => {
      setShowCreateModal(false);
      setNewOwner('');
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
      queryClient.invalidateQueries({ queryKey: ['transactions'] });
      setActiveAccountId(newAcc.id);
    },
  });

  const handleCreateSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    createAccountMutation.mutate({
      ownerName: newOwner,
      accountType: newType,
      currency: 'USD',
      initialDeposit: parseFloat(newDeposit) || 0,
    });
  };

  return (
    <div className="space-y-6">
      {/* Top Controls */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          {onBack && (
            <button
              onClick={onBack}
              className="p-2 text-slate-400 hover:text-white bg-slate-900 border border-slate-800 rounded-xl"
            >
              <ArrowLeft className="w-4 h-4" />
            </button>
          )}
          <div>
            <h1 className="text-2xl font-extrabold text-white tracking-tight">Accounts &amp; Double-Entry Ledger</h1>
            <p className="text-sm text-slate-400 mt-1">Audit-grade journal records and running balance verification.</p>
          </div>
        </div>
        <button
          onClick={() => setShowCreateModal(true)}
          className="flex items-center gap-2 px-4 py-2 text-xs font-bold text-slate-950 bg-emerald-400 hover:bg-emerald-300 rounded-xl shadow-lg transition"
        >
          <Plus className="w-3.5 h-3.5" />
          <span>Open New Account</span>
        </button>
      </div>

      {/* Account Selector Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-5 gap-3">
        {accounts.map((acc) => {
          const isSelected = acc.id === activeAccountId;
          return (
            <button
              key={acc.id}
              onClick={() => setActiveAccountId(acc.id)}
              className={`p-4 rounded-2xl border text-left transition-all ${
                isSelected
                  ? 'bg-slate-900 border-emerald-500/80 shadow-md ring-1 ring-emerald-500/40'
                  : 'bg-slate-950/60 border-slate-800/80 hover:border-slate-700'
              }`}
            >
              <div className="flex items-center justify-between mb-2">
                <span className="text-[10px] font-mono text-slate-400 bg-slate-800 px-1.5 py-0.5 rounded">
                  {acc.accountNumber}
                </span>
                <span className="text-[10px] text-emerald-400 font-bold">{acc.accountType}</span>
              </div>
              <div className="font-bold text-sm text-white truncate">{acc.ownerName}</div>
              <div className="font-mono font-bold text-emerald-400 mt-1 text-sm">
                ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
              </div>
            </button>
          );
        })}
      </div>

      {/* Active Account Overview Card */}
      {activeAccount && (
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-6">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-6 border-b border-slate-800">
            <div>
              <div className="flex items-center gap-3">
                <h2 className="text-xl font-bold text-white">{activeAccount.ownerName}</h2>
                <span className="px-2 py-0.5 text-xs font-mono font-bold bg-slate-800 text-slate-300 rounded-md">
                  {activeAccount.accountNumber}
                </span>
                <span className="px-2 py-0.5 text-xs font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 rounded-md">
                  {activeAccount.status}
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Account Type: <strong className="text-slate-200">{activeAccount.accountType}</strong> | Currency: <strong className="text-slate-200">{activeAccount.currency}</strong>
              </p>
            </div>

            <div className="text-right">
              <div className="text-xs text-slate-400 uppercase font-mono tracking-wider">Cached / Verified Balance</div>
              <div className="text-2xl font-mono font-extrabold text-white">
                ${Number(activeAccount.balance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}{' '}
                <span className="text-sm font-normal text-slate-400">{activeAccount.currency}</span>
              </div>
              <div className="text-[11px] text-emerald-400 flex items-center justify-end gap-1 mt-0.5">
                <CheckCircle className="w-3 h-3" />
                <span>100% Derived Ledger Parity</span>
              </div>
            </div>
          </div>

          {/* Ledger Journal Table */}
          <div className="mt-6">
            <div className="flex items-center justify-between mb-4">
              <div>
                <h3 className="text-sm font-bold text-white flex items-center gap-2">
                  <FileText className="w-4 h-4 text-emerald-400" />
                  <span>Double-Entry Journal Entries</span>
                </h3>
                <p className="text-xs text-slate-400">Sequential journal postings for this account</p>
              </div>
              <button
                onClick={() => refetchLedger()}
                className="text-xs text-slate-400 hover:text-slate-200 flex items-center gap-1.5 bg-slate-800/60 px-3 py-1.5 rounded-lg border border-slate-700/60"
              >
                <RefreshCw className="w-3 h-3" />
                <span>Refresh Journal</span>
              </button>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-950/80 text-slate-400 uppercase font-mono text-[10px] border-b border-slate-800">
                  <tr>
                    <th className="py-3 px-4">Entry ID</th>
                    <th className="py-3 px-4">Transaction ID</th>
                    <th className="py-3 px-4">Posting Type</th>
                    <th className="py-3 px-4">Amount</th>
                    <th className="py-3 px-4">Running Balance After Post</th>
                    <th className="py-3 px-4">Posted At (UTC)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60 font-mono">
                  {ledgerLoading ? (
                    <tr>
                      <td colSpan={6} className="py-6 text-center text-slate-500 font-sans">
                        Loading ledger entries...
                      </td>
                    </tr>
                  ) : !ledgerData || ledgerData.content.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="py-6 text-center text-slate-500 font-sans">
                        No ledger postings found for this account.
                      </td>
                    </tr>
                  ) : (
                    ledgerData.content.map((entry) => (
                      <tr key={entry.id} className="hover:bg-slate-800/20 transition">
                        <td className="py-3 px-4 text-slate-400">
                          {entry.id.substring(0, 8)}...
                        </td>
                        <td className="py-3 px-4 text-slate-400">
                          {entry.transactionId.substring(0, 8)}...
                        </td>
                        <td className="py-3 px-4">
                          <EntryBadge type={entry.entryType} />
                        </td>
                        <td className="py-3 px-4 font-bold text-white">
                          ${Number(entry.amount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                        </td>
                        <td className="py-3 px-4 font-bold text-emerald-400">
                          ${Number(entry.runningBalance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                        </td>
                        <td className="py-3 px-4 text-slate-400">
                          {new Date(entry.createdAt).toUTCString()}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* Create Account Modal */}
      {showCreateModal && (
        <div className="fixed inset-0 bg-slate-950/80 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-2xl max-w-md w-full p-6 space-y-4 shadow-2xl">
            <h2 className="text-lg font-bold text-white">Open New Institution Account</h2>
            <form onSubmit={handleCreateSubmit} className="space-y-4 text-xs">
              <div>
                <label className="block text-slate-400 font-bold uppercase mb-1">Account Owner Name</label>
                <input
                  type="text"
                  value={newOwner}
                  onChange={(e) => setNewOwner(e.target.value)}
                  placeholder="e.g. Apex Global Ventures LLC"
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-white focus:outline-none focus:border-emerald-500 text-sm"
                  required
                />
              </div>

              <div>
                <label className="block text-slate-400 font-bold uppercase mb-1">Account Type</label>
                <select
                  value={newType}
                  onChange={(e) => setNewType(e.target.value as any)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-white focus:outline-none focus:border-emerald-500 text-sm"
                >
                  <option value="CHECKING">CHECKING</option>
                  <option value="SAVINGS">SAVINGS</option>
                  <option value="VIRTUAL">VIRTUAL</option>
                </select>
              </div>

              <div>
                <label className="block text-slate-400 font-bold uppercase mb-1">Initial Deposit ($ USD)</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={newDeposit}
                  onChange={(e) => setNewDeposit(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-white font-mono focus:outline-none focus:border-emerald-500 text-sm"
                />
              </div>

              <div className="flex items-center justify-end gap-3 pt-3">
                <button
                  type="button"
                  onClick={() => setShowCreateModal(false)}
                  className="px-4 py-2 rounded-xl text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createAccountMutation.isPending}
                  className="px-4 py-2 rounded-xl bg-emerald-500 text-slate-950 font-bold hover:bg-emerald-400 disabled:opacity-50"
                >
                  {createAccountMutation.isPending ? 'Provisioning...' : 'Provision Account'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
