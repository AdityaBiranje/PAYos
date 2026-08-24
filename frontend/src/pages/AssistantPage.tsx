import React, { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { agentApi } from '../api/agentApi';
import { AgentQueryResponse } from '../types';
import { 
  BotMessageSquare, 
  Send, 
  Sparkles, 
  Wrench, 
  CheckCircle, 
  AlertCircle, 
  FileText, 
  Layers, 
  ArrowRight,
  RotateCcw
} from 'lucide-react';

interface ChatMessage {
  id: string;
  sender: 'user' | 'agent';
  text: string;
  toolsUsed?: string[];
  data?: Record<string, any>;
  timestamp: string;
}

interface AssistantPageProps {
  initialQuery?: string;
}

export const AssistantPage: React.FC<AssistantPageProps> = ({ initialQuery }) => {
  const [queryInput, setQueryInput] = useState<string>(initialQuery || '');
  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      id: 'welcome',
      sender: 'agent',
      text: "Hello! I am PayOS AI, your autonomous banking compliance and ledger assistant. I can inspect live accounts, query the double-entry journal, run real-time anomaly detection rules, and draft BSA/AML compliance notes using real database-backed tool calls.",
      timestamp: new Date().toLocaleTimeString(),
    },
  ]);

  const queryMutation = useMutation({
    mutationFn: agentApi.queryAgent,
    onSuccess: (data: AgentQueryResponse) => {
      const agentMsg: ChatMessage = {
        id: `agent-${Date.now()}`,
        sender: 'agent',
        text: data.answer,
        toolsUsed: data.toolsUsed,
        data: data.data,
        timestamp: new Date().toLocaleTimeString(),
      };
      setMessages((prev) => [...prev, agentMsg]);
    },
    onError: (err: any) => {
      const errorMsg: ChatMessage = {
        id: `error-${Date.now()}`,
        sender: 'agent',
        text: `Error contacting agent service: ${err.message || 'Unknown error'}`,
        timestamp: new Date().toLocaleTimeString(),
      };
      setMessages((prev) => [...prev, errorMsg]);
    },
  });

  const handleSend = (textToSend?: string) => {
    const text = (textToSend || queryInput).trim();
    if (!text) return;

    const userMsg: ChatMessage = {
      id: `user-${Date.now()}`,
      sender: 'user',
      text,
      timestamp: new Date().toLocaleTimeString(),
    };

    setMessages((prev) => [...prev, userMsg]);
    setQueryInput('');
    queryMutation.mutate(text);
  };

  const samplePrompts = [
    "What is the live balance of account ACC-10001?",
    "Detect anomalies on account ACC-10001 and list any flags",
    "Search all settled RTP transactions in the system",
    "Draft BSA/AML compliance memorandum for transaction t1111111-0002-4000-8000-000000000002",
  ];

  return (
    <div className="max-w-5xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-extrabold text-white tracking-tight">Autonomous AI Banking Assistant</h1>
            <span className="px-2 py-0.5 text-xs font-mono font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 rounded-md">
              TOOL-CALLING ENABLED
            </span>
          </div>
          <p className="text-sm text-slate-400 mt-1">
            Grounded directly against live double-entry ledger records and real-time fraud rules.
          </p>
        </div>
        <button
          onClick={() =>
            setMessages([
              {
                id: 'welcome',
                sender: 'agent',
                text: "Assistant session reset. Ready to inspect accounts, transactions, and compliance records.",
                timestamp: new Date().toLocaleTimeString(),
              },
            ])
          }
          className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-400 hover:text-white bg-slate-900 border border-slate-800 rounded-xl"
        >
          <RotateCcw className="w-3.5 h-3.5" />
          <span>Clear Session</span>
        </button>
      </div>

      {/* Suggested Prompts */}
      <div className="space-y-2">
        <div className="text-[11px] font-mono uppercase text-slate-500 font-bold tracking-wider">
          Suggested Agent Workflows:
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          {samplePrompts.map((prompt, i) => (
            <button
              key={i}
              onClick={() => handleSend(prompt)}
              className="text-left text-xs bg-slate-900/60 hover:bg-slate-800/80 border border-slate-800 hover:border-slate-700 rounded-xl p-3 text-slate-300 flex items-center justify-between gap-2 transition group"
            >
              <span className="truncate">{prompt}</span>
              <ArrowRight className="w-3.5 h-3.5 text-slate-600 group-hover:text-emerald-400 shrink-0" />
            </button>
          ))}
        </div>
      </div>

      {/* Chat Feed */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-6 min-h-[420px] max-h-[560px] overflow-y-auto space-y-4 shadow-sm">
        {messages.map((msg) => (
          <div
            key={msg.id}
            className={`flex gap-3.5 ${msg.sender === 'user' ? 'justify-end' : 'justify-start'}`}
          >
            {msg.sender === 'agent' && (
              <div className="w-8 h-8 rounded-xl bg-gradient-to-tr from-emerald-600 to-teal-500 flex items-center justify-center text-white shrink-0 mt-1 shadow-md shadow-emerald-950/40">
                <BotMessageSquare className="w-4 h-4" />
              </div>
            )}

            <div
              className={`max-w-2xl rounded-2xl p-4 text-xs leading-relaxed space-y-3 ${
                msg.sender === 'user'
                  ? 'bg-emerald-600 text-white rounded-br-none'
                  : 'bg-slate-950/80 border border-slate-800 text-slate-200 rounded-bl-none shadow-sm'
              }`}
            >
              {/* Tool Execution Transparency Badges (Interview Feature!) */}
              {msg.toolsUsed && msg.toolsUsed.length > 0 && (
                <div className="pb-2.5 border-b border-slate-800/80 flex flex-wrap items-center gap-1.5">
                  <div className="flex items-center gap-1 text-[11px] font-mono text-emerald-400 font-bold">
                    <Wrench className="w-3 h-3" />
                    <span>Tools Executed:</span>
                  </div>
                  {msg.toolsUsed.map((tool) => (
                    <span
                      key={tool}
                      className="px-2 py-0.5 rounded text-[11px] font-mono font-semibold bg-emerald-500/10 text-emerald-300 border border-emerald-500/30"
                    >
                      @{tool}()
                    </span>
                  ))}
                </div>
              )}

              {/* Message Body */}
              <div className="whitespace-pre-wrap font-sans text-xs">
                {msg.text}
              </div>

              {/* Structured Compliance Memo Preview */}
              {msg.data?.complianceNote?.complianceNote && (
                <div className="mt-2 bg-slate-900 border border-slate-700/80 rounded-xl p-3 font-mono text-[11px] text-slate-300 whitespace-pre-wrap leading-relaxed shadow-inner">
                  <div className="flex items-center gap-2 text-emerald-400 font-bold mb-2 pb-1 border-b border-slate-800">
                    <FileText className="w-3.5 h-3.5" />
                    <span>VERIFIED COMPLIANCE MEMORANDUM</span>
                  </div>
                  {msg.data.complianceNote.complianceNote}
                </div>
              )}

              <div
                className={`text-[10px] text-right font-mono ${
                  msg.sender === 'user' ? 'text-emerald-200' : 'text-slate-500'
                }`}
              >
                {msg.timestamp}
              </div>
            </div>
          </div>
        ))}

        {queryMutation.isPending && (
          <div className="flex gap-3.5 items-start">
            <div className="w-8 h-8 rounded-xl bg-emerald-600/30 flex items-center justify-center text-emerald-400 shrink-0">
              <Sparkles className="w-4 h-4 animate-spin" />
            </div>
            <div className="bg-slate-950/80 border border-slate-800 rounded-2xl rounded-bl-none p-4 text-xs text-slate-400 flex items-center gap-2">
              <span className="w-2 h-2 rounded-full bg-emerald-400 animate-ping"></span>
              <span>Agent inspecting live ledger &amp; executing tool calls...</span>
            </div>
          </div>
        )}
      </div>

      {/* Input Box */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          handleSend();
        }}
        className="flex items-center gap-3"
      >
        <div className="relative flex-1">
          <input
            type="text"
            value={queryInput}
            onChange={(e) => setQueryInput(e.target.value)}
            placeholder="Ask the AI agent about balances, transactions, anomalies, or compliance memos..."
            className="w-full bg-slate-900/90 border border-slate-800 rounded-2xl pl-4 pr-12 py-3.5 text-sm text-white focus:outline-none focus:border-emerald-500 shadow-inner"
          />
          <button
            type="submit"
            disabled={!queryInput.trim() || queryMutation.isPending}
            className="absolute right-2.5 top-2.5 p-2 bg-emerald-500 hover:bg-emerald-400 text-slate-950 rounded-xl transition disabled:opacity-40"
          >
            <Send className="w-4 h-4" />
          </button>
        </div>
      </form>
    </div>
  );
};
