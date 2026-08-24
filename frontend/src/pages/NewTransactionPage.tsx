import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { accountApi } from '../api/accountApi';
import { transactionApi } from '../api/transactionApi';
import { PaymentRail, CreateTransactionRequest, Transaction } from '../types';
import { Zap, Clock, ShieldCheck, RefreshCw, CheckCircle2, AlertCircle, KeyRound, ArrowRight } from 'lucide-react';
import { RailBadge, StatusBadge } from '../components/Badge';

export const NewTransactionPage: React.FC<{ onComplete?: (tx: Transaction) => void }> = ({ onComplete }) => {
  const queryClient = useQueryClient();

  const { data: accounts = [] } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountApi.getAllAccounts,
  });

  const [fromAccountId, setFromAccountId] = useState<string>('');
  const [toAccountId, setToAccountId] = useState<string>('');
  const [amount, setAmount] = useState<string>('500.00');
  const [rail, setRail] = useState<PaymentRail>('RTP');
  const [idempotencyKey, setIdempotencyKey] = useState<string>(
    () => `IDEM-${Date.now()}-${Math.random().toString(36).substring(2, 7)}`
  );
  const [resultTx, setResultTx] = useState<Transaction | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  // Set defaults once accounts load
  React.useEffect(() => {
    if (accounts.length >= 2) {
      if (!fromAccountId) setFromAccountId(accounts[0].id);
      if (!toAccountId) setToAccountId(accounts[1].id);
    }
  }, [accounts]);

  const selectedFromAccount = accounts.find((a) => a.id === fromAccountId);
  const selectedToAccount = accounts.find((a) => a.id === toAccountId);

  const transferMutation = useMutation({
    mutationFn: (req: CreateTransactionRequest) =>
      transactionApi.initiateTransaction(req, idempotencyKey),
    onSuccess: (data) => {
      setResultTx(data);
      setErrorMessage(null);
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
      queryClient.invalidateQueries({ queryKey: ['transactions'] });
      queryClient.invalidateQueries({ queryKey: ['anomalies'] });
      if (onComplete) onComplete(data);
    },
    onError: (error: any) => {
      setErrorMessage(error.message || 'Transaction execution failed');
      setResultTx(null);
    },
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setResultTx(null);

    const numAmount = parseFloat(amount);
    if (isNaN(numAmount) || numAmount <= 0) {
      setErrorMessage('Please enter a valid positive amount.');
      return;
    }

    if (!fromAccountId || !toAccountId) {
      setErrorMessage('Please select both sender and destination accounts.');
      return;
    }

    if (fromAccountId === toAccountId) {
      setErrorMessage('Cannot transfer funds to the same account.');
      return;
    }

    transferMutation.mutate({
      fromAccountId,
      toAccountId,
      amount: numAmount,
      currency: 'USD',
      rail,
      type: 'TRANSFER',
    });
  };

  const generateNewKey = () => {
    setIdempotencyKey(`IDEM-${Date.now()}-${Math.random().toString(36).substring(2, 7)}`);
  };

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold text-white tracking-tight">Initiate Payment Transfer</h1>
        <p className="text-sm text-slate-400 mt-1">
          Execute multi-rail funds movement with real-time double-entry ledgering and idempotency protection.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Form Card */}
        <div className="lg:col-span-2 bg-slate-900/60 border border-slate-800 rounded-2xl p-6">
          <form onSubmit={handleSubmit} className="space-y-5">
            {/* From Account */}
            <div>
              <label className="block text-xs font-bold text-slate-400 uppercase tracking-wider mb-1.5">
                Origin Account (Debit)
              </label>
              <select
                value={fromAccountId}
                onChange={(e) => setFromAccountId(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-emerald-500 transition"
              >
                {accounts.map((acc) => (
                  <option key={acc.id} value={acc.id}>
                    {acc.ownerName} ({acc.accountNumber}) — Available: ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                  </option>
                ))}
              </select>
              {selectedFromAccount && (
                <div className="mt-1 text-xs text-slate-400 flex items-center justify-between">
                  <span>Current Live Balance:</span>
                  <span className="font-mono font-bold text-emerald-400">
                    ${Number(selectedFromAccount.balance).toLocaleString('en-US', { minimumFractionDigits: 2 })} {selectedFromAccount.currency}
                  </span>
                </div>
              )}
            </div>

            {/* To Account */}
            <div>
              <label className="block text-xs font-bold text-slate-400 uppercase tracking-wider mb-1.5">
                Destination Account (Credit)
              </label>
              <select
                value={toAccountId}
                onChange={(e) => setToAccountId(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-emerald-500 transition"
              >
                {accounts.map((acc) => (
                  <option key={acc.id} value={acc.id} disabled={acc.id === fromAccountId}>
                    {acc.ownerName} ({acc.accountNumber}) — Balance: ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                  </option>
                ))}
              </select>
            </div>

            {/* Amount */}
            <div>
              <label className="block text-xs font-bold text-slate-400 uppercase tracking-wider mb-1.5">
                Transfer Amount ($ USD)
              </label>
              <div className="relative">
                <span className="absolute left-3.5 top-2.5 text-slate-500 font-mono text-sm">$</span>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="0.00"
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-8 pr-4 py-2.5 text-sm font-mono text-white focus:outline-none focus:border-emerald-500 transition"
                  required
                />
              </div>
            </div>

            {/* Payment Rail Strategy Selection */}
            <div>
              <label className="block text-xs font-bold text-slate-400 uppercase tracking-wider mb-2">
                Settlement Payment Rail
              </label>
              <div className="grid grid-cols-3 gap-3">
                <button
                  type="button"
                  onClick={() => setRail('RTP')}
                  className={`p-3.5 rounded-xl border text-left transition ${
                    rail === 'RTP'
                      ? 'bg-emerald-950/40 border-emerald-500/80 text-white shadow-sm'
                      : 'bg-slate-950 border-slate-800 text-slate-400 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center gap-2 mb-1">
                    <Zap className={`w-4 h-4 ${rail === 'RTP' ? 'text-emerald-400' : 'text-slate-500'}`} />
                    <span className="font-bold text-sm">RTP</span>
                  </div>
                  <p className="text-[11px] text-slate-400">Instant 24/7/365</p>
                </button>

                <button
                  type="button"
                  onClick={() => setRail('ACH')}
                  className={`p-3.5 rounded-xl border text-left transition ${
                    rail === 'ACH'
                      ? 'bg-blue-950/40 border-blue-500/80 text-white shadow-sm'
                      : 'bg-slate-950 border-slate-800 text-slate-400 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center gap-2 mb-1">
                    <Clock className={`w-4 h-4 ${rail === 'ACH' ? 'text-blue-400' : 'text-slate-500'}`} />
                    <span className="font-bold text-sm">ACH</span>
                  </div>
                  <p className="text-[11px] text-slate-400">Batched T+1 Window</p>
                </button>

                <button
                  type="button"
                  onClick={() => setRail('WIRE')}
                  className={`p-3.5 rounded-xl border text-left transition ${
                    rail === 'WIRE'
                      ? 'bg-amber-950/40 border-amber-500/80 text-white shadow-sm'
                      : 'bg-slate-950 border-slate-800 text-slate-400 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center gap-2 mb-1">
                    <ShieldCheck className={`w-4 h-4 ${rail === 'WIRE' ? 'text-amber-400' : 'text-slate-500'}`} />
                    <span className="font-bold text-sm">WIRE</span>
                  </div>
                  <p className="text-[11px] text-slate-400">Cutoff 17:00 ET</p>
                </button>
              </div>
            </div>

            {/* Idempotency Key Section (Interview Highlight) */}
            <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-3.5">
              <div className="flex items-center justify-between mb-1.5">
                <div className="flex items-center gap-1.5 text-xs font-semibold text-slate-300">
                  <KeyRound className="w-3.5 h-3.5 text-amber-400" />
                  <span>Idempotency-Key Header</span>
                </div>
                <button
                  type="button"
                  onClick={generateNewKey}
                  className="text-[11px] text-emerald-400 hover:text-emerald-300 flex items-center gap-1"
                >
                  <RefreshCw className="w-3 h-3" />
                  <span>Regenerate</span>
                </button>
              </div>
              <input
                type="text"
                value={idempotencyKey}
                onChange={(e) => setIdempotencyKey(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-slate-300 focus:outline-none focus:border-emerald-500"
                required
              />
              <p className="text-[10px] text-slate-500 mt-1.5">
                Retrying with the same key safely returns the cached transaction without double-posting.
              </p>
            </div>

            {/* Error Display */}
            {errorMessage && (
              <div className="bg-rose-950/40 border border-rose-800/60 rounded-xl p-3 flex items-start gap-2.5 text-rose-300 text-xs">
                <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
                <div>
                  <span className="font-bold">Transaction Rejected: </span>
                  {errorMessage}
                </div>
              </div>
            )}

            {/* Submit Button */}
            <button
              type="submit"
              disabled={transferMutation.isPending}
              className="w-full bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold py-3 px-4 rounded-xl shadow-lg shadow-emerald-950/50 flex items-center justify-center gap-2 transition disabled:opacity-50"
            >
              {transferMutation.isPending ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin" />
                  <span>Processing Transfer &amp; Posting Ledger...</span>
                </>
              ) : (
                <>
                  <Zap className="w-4 h-4 fill-current" />
                  <span>Execute Payment via {rail}</span>
                </>
              )}
            </button>
          </form>
        </div>

        {/* Rail & Architecture Explanation Card */}
        <div className="space-y-4">
          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 text-xs space-y-3">
            <h3 className="font-bold text-sm text-white flex items-center gap-2">
              <Zap className="w-4 h-4 text-emerald-400" />
              <span>Rail Routing Mechanics</span>
            </h3>

            <div className="space-y-2 text-slate-400 leading-relaxed">
              <div className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800/80">
                <div className="font-bold text-slate-200 flex items-center justify-between">
                  <span>RTP (The Clearing House)</span>
                  <span className="text-[10px] text-emerald-400 font-mono">Synchronous</span>
                </div>
                <p className="text-[11px] mt-1">
                  Settles instantly within the API execution cycle. Both ledger entries post immediately.
                </p>
              </div>

              <div className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800/80">
                <div className="font-bold text-slate-200 flex items-center justify-between">
                  <span>ACH (FedACH / NACHA)</span>
                  <span className="text-[10px] text-blue-400 font-mono">Batched</span>
                </div>
                <p className="text-[11px] mt-1">
                  Queued in <code className="text-yellow-400">PENDING</code> state. Clears during scheduled batch runs or manual settlement trigger.
                </p>
              </div>

              <div className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800/80">
                <div className="font-bold text-slate-200 flex items-center justify-between">
                  <span>Fedwire Funds Service</span>
                  <span className="text-[10px] text-amber-400 font-mono">Cutoff 17:00</span>
                </div>
                <p className="text-[11px] mt-1">
                  High-value gross settlement. Settles same-day if received before cutoff hour, or next business day otherwise.
                </p>
              </div>
            </div>
          </div>

          {/* Success Summary Result */}
          {resultTx && (
            <div className="bg-emerald-950/30 border border-emerald-500/40 rounded-2xl p-5 text-xs space-y-3 animate-fadeIn">
              <div className="flex items-center gap-2 text-emerald-400 font-bold text-sm">
                <CheckCircle2 className="w-5 h-5" />
                <span>Transaction Executed!</span>
              </div>
              <div className="space-y-1.5 font-mono text-slate-300">
                <div className="flex justify-between">
                  <span className="text-slate-500">Tx ID:</span>
                  <span>{resultTx.id.substring(0, 13)}...</span>
                </div>
                <div className="flex justify-between items-center">
                  <span className="text-slate-500">Status:</span>
                  <StatusBadge status={resultTx.status} />
                </div>
                <div className="flex justify-between items-center">
                  <span className="text-slate-500">Rail:</span>
                  <RailBadge rail={resultTx.rail} />
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Amount:</span>
                  <span className="font-bold text-white">${Number(resultTx.amount).toFixed(2)} USD</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Idempotency Key:</span>
                  <span className="text-[10px] text-slate-400 truncate max-w-[150px]">{resultTx.requestKey}</span>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
