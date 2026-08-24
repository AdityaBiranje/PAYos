import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { accountApi } from '../api/accountApi';
import { transactionApi } from '../api/transactionApi';
import { anomalyApi } from '../api/anomalyApi';
import { StatCard } from '../components/StatCard';
import { RailBadge, StatusBadge } from '../components/Badge';
import { 
  Wallet, 
  ArrowUpRight, 
  ShieldAlert, 
  Zap, 
  TrendingUp, 
  ArrowRight,
  RefreshCw
} from 'lucide-react';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, Cell } from 'recharts';

interface DashboardPageProps {
  onNavigate: (tab: any, accountId?: string) => void;
}

export const DashboardPage: React.FC<DashboardPageProps> = ({ onNavigate }) => {
  const { data: accounts = [], isLoading: accountsLoading, refetch: refetchAccounts } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountApi.getAllAccounts,
    refetchInterval: 5000,
  });

  const { data: transactions = [], isLoading: txLoading, refetch: refetchTxs } = useQuery({
    queryKey: ['transactions'],
    queryFn: () => transactionApi.searchTransactions(),
    refetchInterval: 5000,
  });

  const { data: anomalies = [] } = useQuery({
    queryKey: ['anomalies'],
    queryFn: () => anomalyApi.listAnomalies(true),
    refetchInterval: 5000,
  });

  const totalLiquidity = accounts
    .filter(a => a.accountNumber !== 'SYS-SETTLEMENT-001')
    .reduce((sum, a) => sum + Number(a.balance), 0);

  const settledCount = transactions.filter(t => t.status === 'SETTLED').length;
  const pendingCount = transactions.filter(t => t.status === 'PENDING').length;

  // Chart data: transaction volume by rail
  const railData = [
    {
      name: 'RTP',
      count: transactions.filter(t => t.rail === 'RTP').length,
      volume: transactions.filter(t => t.rail === 'RTP').reduce((sum, t) => sum + Number(t.amount), 0),
      color: '#10b981',
    },
    {
      name: 'ACH',
      count: transactions.filter(t => t.rail === 'ACH').length,
      volume: transactions.filter(t => t.rail === 'ACH').reduce((sum, t) => sum + Number(t.amount), 0),
      color: '#3b82f6',
    },
    {
      name: 'WIRE',
      count: transactions.filter(t => t.rail === 'WIRE').length,
      volume: transactions.filter(t => t.rail === 'WIRE').reduce((sum, t) => sum + Number(t.amount), 0),
      color: '#f59e0b',
    },
  ];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-white tracking-tight">Payment Operations &amp; Ledger Overview</h1>
          <p className="text-sm text-slate-400 mt-1">Real-time status across multi-rail settlement engines and double-entry accounts.</p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={() => { refetchAccounts(); refetchTxs(); }}
            className="flex items-center gap-2 px-3 py-2 text-xs font-medium text-slate-300 bg-slate-800 hover:bg-slate-700 border border-slate-700 rounded-xl transition"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Sync Ledger</span>
          </button>
          <button
            onClick={() => onNavigate('transfer')}
            className="flex items-center gap-2 px-4 py-2 text-xs font-bold text-slate-950 bg-emerald-400 hover:bg-emerald-300 rounded-xl shadow-lg shadow-emerald-950/50 transition"
          >
            <Zap className="w-3.5 h-3.5 fill-current" />
            <span>Initiate Transfer</span>
          </button>
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          title="Total Liquidity"
          value={`$${totalLiquidity.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`}
          subtitle="Across customer accounts"
          icon={Wallet}
          trend="+100% Invariant Parity"
          trendPositive={true}
        />
        <StatCard
          title="Settled Transactions"
          value={settledCount}
          subtitle={`${pendingCount} pending in ACH batch`}
          icon={TrendingUp}
        />
        <StatCard
          title="Active Accounts"
          value={accounts.length}
          subtitle="Checking, Savings &amp; Virtual"
          icon={ArrowUpRight}
        />
        <StatCard
          title="Compliance Flags"
          value={anomalies.length}
          subtitle={anomalies.length > 0 ? "Requires compliance review" : "No open risks"}
          icon={ShieldAlert}
          trend={anomalies.length > 0 ? "Action Required" : "Compliant"}
          trendPositive={anomalies.length === 0}
        />
      </div>

      {/* Main Grid: Accounts & Rail Distribution */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Accounts Card (2 cols) */}
        <div className="lg:col-span-2 bg-slate-900/60 border border-slate-800 rounded-2xl p-6">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h2 className="text-base font-bold text-white">Live Accounts &amp; Balances</h2>
              <p className="text-xs text-slate-400">Maintained via strict double-entry ledger entries</p>
            </div>
            <button
              onClick={() => onNavigate('accounts')}
              className="text-xs font-semibold text-emerald-400 hover:text-emerald-300 flex items-center gap-1"
            >
              <span>View All</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          </div>

          <div className="divide-y divide-slate-800/80">
            {accounts.slice(0, 5).map((acc) => (
              <div
                key={acc.id}
                onClick={() => onNavigate('accounts', acc.id)}
                className="py-3.5 flex items-center justify-between hover:bg-slate-800/30 px-3 rounded-xl transition cursor-pointer"
              >
                <div className="space-y-0.5">
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-sm text-slate-100">{acc.ownerName}</span>
                    <span className="text-[11px] font-mono text-slate-400 bg-slate-800 px-1.5 py-0.2 rounded">
                      {acc.accountNumber}
                    </span>
                  </div>
                  <div className="text-xs text-slate-400 flex items-center gap-2">
                    <span>{acc.accountType}</span>
                    <span>•</span>
                    <span className="text-emerald-400 font-medium">ACTIVE</span>
                  </div>
                </div>

                <div className="text-right">
                  <div className="font-mono font-bold text-sm text-white">
                    ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                  </div>
                  <div className="text-[11px] text-slate-400">{acc.currency}</div>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Rail Distribution Chart */}
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-6 flex flex-col justify-between">
          <div>
            <h2 className="text-base font-bold text-white mb-1">Volume by Settlement Rail</h2>
            <p className="text-xs text-slate-400 mb-4">Total amount processed per payment rail</p>
            <div className="h-44 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={railData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                  <XAxis dataKey="name" stroke="#64748b" fontSize={11} tickLine={false} />
                  <YAxis stroke="#64748b" fontSize={11} tickLine={false} tickFormatter={(val) => `$${val > 1000 ? (val/1000).toFixed(0) + 'k' : val}`} />
                  <Tooltip
                    contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', borderRadius: '0.75rem', fontSize: '12px' }}
                    formatter={(value: any) => [`$${Number(value).toLocaleString()}`, 'Processed Volume']}
                  />
                  <Bar dataKey="volume" radius={[6, 6, 0, 0]}>
                    {railData.map((entry, index) => (
                      <Cell key={`cell-${index}`} fill={entry.color} />
                    ))}
                  </Bar>
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="grid grid-cols-3 gap-2 pt-4 border-t border-slate-800 text-center">
            {railData.map(r => (
              <div key={r.name} className="bg-slate-950/60 rounded-xl p-2 border border-slate-800/80">
                <div className="text-[10px] font-bold text-slate-400 font-mono">{r.name}</div>
                <div className="text-xs font-bold text-white mt-0.5">{r.count} txns</div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Recent Transactions Feed */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-6">
        <div className="flex items-center justify-between mb-4">
          <div>
            <h2 className="text-base font-bold text-white">Recent Payment Transactions</h2>
            <p className="text-xs text-slate-400">Live multi-rail transaction journal feed</p>
          </div>
          <button
            onClick={() => onNavigate('transactions')}
            className="text-xs font-semibold text-emerald-400 hover:text-emerald-300 flex items-center gap-1"
          >
            <span>View All</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950/60 text-slate-400 uppercase font-mono text-[10px] border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Transaction ID / Key</th>
                <th className="py-3 px-4">From &rarr; To</th>
                <th className="py-3 px-4">Rail</th>
                <th className="py-3 px-4">Amount</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4">Created</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {transactions.slice(0, 6).map((tx) => (
                <tr key={tx.id} className="hover:bg-slate-800/20 transition">
                  <td className="py-3 px-4 font-mono text-slate-300">
                    <div>{tx.id.substring(0, 8)}...</div>
                    <div className="text-[10px] text-slate-500">{tx.requestKey}</div>
                  </td>
                  <td className="py-3 px-4">
                    <span className="font-mono text-slate-300">{tx.fromAccountNumber || 'Deposit/Ext'}</span>
                    <span className="text-slate-500 mx-1.5">&rarr;</span>
                    <span className="font-mono text-slate-300">{tx.toAccountNumber || 'Withdraw/Ext'}</span>
                  </td>
                  <td className="py-3 px-4">
                    <RailBadge rail={tx.rail} />
                  </td>
                  <td className="py-3 px-4 font-mono font-bold text-white">
                    ${Number(tx.amount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                  </td>
                  <td className="py-3 px-4">
                    <StatusBadge status={tx.status} />
                  </td>
                  <td className="py-3 px-4 text-slate-400">
                    {new Date(tx.createdAt).toLocaleTimeString()}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
