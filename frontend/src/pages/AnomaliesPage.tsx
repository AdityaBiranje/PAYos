import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { anomalyApi } from '../api/anomalyApi';
import { accountApi } from '../api/accountApi';
import { SeverityBadge } from '../components/Badge';
import { ShieldAlert, AlertTriangle, RefreshCw, Eye, Sparkles, CheckCircle2 } from 'lucide-react';

interface AnomaliesPageProps {
  onSelectTxForAi?: (txId: string) => void;
}

export const AnomaliesPage: React.FC<AnomaliesPageProps> = ({ onSelectTxForAi }) => {
  const queryClient = useQueryClient();
  const [openOnly, setOpenOnly] = useState<boolean>(false);
  const [selectedScanAccount, setSelectedScanAccount] = useState<string>('');
  const [scanResult, setScanResult] = useState<string | null>(null);

  const { data: accounts = [] } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountApi.getAllAccounts,
  });

  const { data: anomalies = [], isLoading, refetch } = useQuery({
    queryKey: ['anomalies', openOnly],
    queryFn: () => anomalyApi.listAnomalies(openOnly),
    refetchInterval: 5000,
  });

  React.useEffect(() => {
    if (accounts.length > 0 && !selectedScanAccount) {
      setSelectedScanAccount(accounts[0].id);
    }
  }, [accounts]);

  const scanMutation = useMutation({
    mutationFn: (accId: string) => anomalyApi.scanAccount(accId, 48),
    onSuccess: (flags) => {
      setScanResult(`Scan complete: Found ${flags.length} anomaly flag(s).`);
      queryClient.invalidateQueries({ queryKey: ['anomalies'] });
      setTimeout(() => setScanResult(null), 5000);
    },
  });

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-white tracking-tight">Compliance &amp; Risk Engine</h1>
          <p className="text-sm text-slate-400 mt-1">
            Real-time AML/BSA transaction monitoring, velocity detection, and round-trip cycling detection.
          </p>
        </div>
        <button
          onClick={() => refetch()}
          className="flex items-center gap-2 px-3 py-2 text-xs font-medium text-slate-300 bg-slate-900 hover:bg-slate-800 border border-slate-800 rounded-xl transition"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Refresh Flags</span>
        </button>
      </div>

      {/* Rules Overview Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4">
          <div className="text-[11px] font-mono text-rose-400 font-bold uppercase mb-1">Rule: VELOCITY</div>
          <h3 className="text-sm font-bold text-white">&gt; 3 Txns in 5 Mins</h3>
          <p className="text-xs text-slate-400 mt-1">Detects rapid bursts of automated transfers on a single account.</p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4">
          <div className="text-[11px] font-mono text-amber-400 font-bold uppercase mb-1">Rule: ROUND-TRIP</div>
          <h3 className="text-sm font-bold text-white">Funds Cycling (A &rarr; B &rarr; A)</h3>
          <p className="text-xs text-slate-400 mt-1">Detects cycling of funds back to originating account within 30 minutes.</p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4">
          <div className="text-[11px] font-mono text-blue-400 font-bold uppercase mb-1">Rule: LARGE-AMOUNT</div>
          <h3 className="text-sm font-bold text-white">&ge; $10,000.00 CTR</h3>
          <p className="text-xs text-slate-400 mt-1">Flags high-value gross settlements exceeding CTR threshold.</p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4">
          <div className="text-[11px] font-mono text-emerald-400 font-bold uppercase mb-1">Rule: UNUSUAL-TIME</div>
          <h3 className="text-sm font-bold text-white">Off-Hours Settlement</h3>
          <p className="text-xs text-slate-400 mt-1">Flags elevated transfers processed between 01:00 and 04:00 UTC.</p>
        </div>
      </div>

      {/* Manual Scan Bar */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 flex flex-wrap items-center justify-between gap-4 text-xs">
        <div className="flex items-center gap-3">
          <ShieldAlert className="w-4 h-4 text-emerald-400" />
          <span className="font-bold text-white">Targeted Account Rule Scan:</span>
          <select
            value={selectedScanAccount}
            onChange={(e) => setSelectedScanAccount(e.target.value)}
            className="bg-slate-950 border border-slate-800 rounded-xl px-3 py-1.5 text-white focus:outline-none focus:border-emerald-500"
          >
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.ownerName} ({a.accountNumber})
              </option>
            ))}
          </select>
          <button
            onClick={() => selectedScanAccount && scanMutation.mutate(selectedScanAccount)}
            disabled={scanMutation.isPending || !selectedScanAccount}
            className="px-3 py-1.5 bg-emerald-500 text-slate-950 font-bold rounded-xl hover:bg-emerald-400 disabled:opacity-50 transition"
          >
            {scanMutation.isPending ? 'Scanning...' : 'Run 48hr Anomaly Scan'}
          </button>
        </div>

        {scanResult && (
          <div className="text-emerald-400 font-medium flex items-center gap-1.5">
            <CheckCircle2 className="w-4 h-4" />
            <span>{scanResult}</span>
          </div>
        )}
      </div>

      {/* Flagged Table */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl overflow-hidden shadow-sm">
        <div className="px-6 py-4 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <AlertTriangle className="w-4 h-4 text-amber-400" />
            <h2 className="font-bold text-sm text-white">Flagged Transactions Queue</h2>
          </div>
          <label className="flex items-center gap-2 text-xs text-slate-400 cursor-pointer">
            <input
              type="checkbox"
              checked={openOnly}
              onChange={(e) => setOpenOnly(e.target.checked)}
              className="rounded bg-slate-950 border-slate-800 text-emerald-500 focus:ring-0"
            />
            <span>Open Flags Only</span>
          </label>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950/80 text-slate-400 uppercase font-mono text-[10px] border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Flag ID</th>
                <th className="py-3 px-4">Transaction ID</th>
                <th className="py-3 px-4">Violation Type</th>
                <th className="py-3 px-4">Severity</th>
                <th className="py-3 px-4">Risk Rationale / Reason</th>
                <th className="py-3 px-4">Flagged At</th>
                <th className="py-3 px-4 text-right">AI Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {isLoading ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-slate-500">
                    Scanning risk records...
                  </td>
                </tr>
              ) : anomalies.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-slate-500">
                    No active anomaly flags in the queue.
                  </td>
                </tr>
              ) : (
                anomalies.map((flag) => (
                  <tr key={flag.id} className="hover:bg-slate-800/20 transition">
                    <td className="py-3.5 px-4 font-mono text-slate-400">
                      {flag.id.substring(0, 8)}...
                    </td>
                    <td className="py-3.5 px-4 font-mono text-slate-300 font-semibold">
                      {flag.transactionId.substring(0, 8)}...
                    </td>
                    <td className="py-3.5 px-4 font-mono font-bold text-slate-300">
                      {flag.flagType}
                    </td>
                    <td className="py-3.5 px-4">
                      <SeverityBadge severity={flag.severity} />
                    </td>
                    <td className="py-3.5 px-4 text-slate-300 max-w-md">
                      {flag.reason}
                    </td>
                    <td className="py-3.5 px-4 text-slate-400">
                      {new Date(flag.createdAt).toLocaleTimeString()}
                    </td>
                    <td className="py-3.5 px-4 text-right">
                      {onSelectTxForAi && (
                        <button
                          onClick={() => onSelectTxForAi(flag.transactionId)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-emerald-500/10 text-emerald-400 hover:bg-emerald-500/20 border border-emerald-500/30 transition"
                        >
                          <Sparkles className="w-3 h-3" />
                          <span>AI Compliance Note</span>
                        </button>
                      )}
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
