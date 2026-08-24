import React from 'react';
import { 
  LayoutDashboard, 
  ArrowLeftRight, 
  BookOpen, 
  PlusCircle, 
  AlertTriangle, 
  BotMessageSquare,
  Building2
} from 'lucide-react';

export type TabId = 'dashboard' | 'transactions' | 'accounts' | 'transfer' | 'anomalies' | 'assistant';

interface SidebarProps {
  activeTab: TabId;
  onSelectTab: (tab: TabId) => void;
  openAnomaliesCount?: number;
}

export const Sidebar: React.FC<SidebarProps> = ({ activeTab, onSelectTab, openAnomaliesCount = 0 }) => {
  const navItems = [
    { id: 'dashboard' as TabId, label: 'Dashboard', icon: LayoutDashboard },
    { id: 'transfer' as TabId, label: 'New Transfer', icon: PlusCircle, highlight: true },
    { id: 'transactions' as TabId, label: 'Transactions', icon: ArrowLeftRight },
    { id: 'accounts' as TabId, label: 'Accounts & Ledger', icon: BookOpen },
    { id: 'anomalies' as TabId, label: 'Compliance & Risk', icon: AlertTriangle, badge: openAnomaliesCount },
    { id: 'assistant' as TabId, label: 'AI Assistant', icon: BotMessageSquare, isAi: true },
  ];

  return (
    <aside className="w-64 border-r border-slate-800 bg-slate-900/30 flex flex-col justify-between p-4 min-h-[calc(100vh-4rem)]">
      <div className="space-y-1.5">
        <div className="px-3 py-2 text-[11px] font-bold text-slate-500 uppercase tracking-wider font-mono">
          Core Engine
        </div>
        {navItems.map((item) => {
          const Icon = item.icon;
          const isActive = activeTab === item.id;
          return (
            <button
              key={item.id}
              onClick={() => onSelectTab(item.id)}
              className={`w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-sm font-medium transition-all duration-150 ${
                isActive
                  ? item.isAi
                    ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40 shadow-sm'
                    : 'bg-slate-800 text-white border border-slate-700 shadow-sm'
                  : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/50'
              }`}
            >
              <div className="flex items-center gap-3">
                <Icon className={`w-4 h-4 ${isActive ? (item.isAi ? 'text-emerald-400' : 'text-slate-100') : 'text-slate-400'}`} />
                <span>{item.label}</span>
              </div>
              {item.badge !== undefined && item.badge > 0 && (
                <span className="px-1.5 py-0.5 text-[10px] font-bold rounded-full bg-rose-500 text-white">
                  {item.badge}
                </span>
              )}
              {item.isAi && !isActive && (
                <span className="px-1.5 py-0.2 rounded text-[10px] bg-emerald-500/10 text-emerald-400 font-mono">
                  AGENT
                </span>
              )}
            </button>
          );
        })}
      </div>

      <div className="pt-4 border-t border-slate-800/80">
        <div className="bg-slate-950/70 rounded-xl p-3.5 border border-slate-800 text-xs">
          <div className="flex items-center gap-2 text-slate-300 font-semibold mb-1">
            <Building2 className="w-3.5 h-3.5 text-emerald-400" />
            <span>Double-Entry Core</span>
          </div>
          <p className="text-[11px] text-slate-500 leading-relaxed">
            Strict debit/credit parity. Every movement creates balanced ledger entries atomically.
          </p>
        </div>
      </div>
    </aside>
  );
};
