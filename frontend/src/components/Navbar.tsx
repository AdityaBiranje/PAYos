import React from 'react';
import { Layers, ShieldCheck, Activity, Cpu } from 'lucide-react';

export const Navbar: React.FC = () => {
  return (
    <header className="h-16 border-b border-slate-800 bg-slate-900/60 backdrop-blur-md px-6 flex items-center justify-between sticky top-0 z-40">
      <div className="flex items-center gap-3">
        <div className="w-9 h-9 rounded-lg bg-gradient-to-tr from-emerald-600 to-teal-400 flex items-center justify-center shadow-lg shadow-emerald-900/30">
          <Layers className="w-5 h-5 text-white" />
        </div>
        <div>
          <div className="flex items-center gap-2">
            <span className="font-bold text-lg text-white tracking-tight">PayOS<span className="text-emerald-400 font-extrabold">-Lite</span></span>
            <span className="px-1.5 py-0.5 text-[10px] font-mono font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 rounded">BANKING OS</span>
          </div>
          <p className="text-xs text-slate-400 hidden sm:block">Multi-Rail Orchestration & Autonomous Double-Entry Ledger</p>
        </div>
      </div>

      <div className="flex items-center gap-4">
        <div className="hidden md:flex items-center gap-4 text-xs font-mono bg-slate-950/80 px-3 py-1.5 rounded-lg border border-slate-800">
          <div className="flex items-center gap-1.5 text-emerald-400">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse"></span>
            <span>RTP: 24/7 LIVE</span>
          </div>
          <span className="text-slate-700">|</span>
          <div className="flex items-center gap-1.5 text-blue-400">
            <Activity className="w-3.5 h-3.5" />
            <span>ACH: BATCH</span>
          </div>
          <span className="text-slate-700">|</span>
          <div className="flex items-center gap-1.5 text-amber-400">
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>WIRE: CUTOFF 17:00</span>
          </div>
        </div>

        <div className="flex items-center gap-2 bg-emerald-950/40 border border-emerald-800/40 px-3 py-1 rounded-full">
          <Cpu className="w-3.5 h-3.5 text-emerald-400 animate-spin" style={{ animationDuration: '8s' }} />
          <span className="text-xs font-medium text-emerald-300">AI Agent Active</span>
        </div>
      </div>
    </header>
  );
};
