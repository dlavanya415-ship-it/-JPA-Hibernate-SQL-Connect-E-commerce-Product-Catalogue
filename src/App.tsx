/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import {useState} from 'react';
import {Database, ShieldCheck, Gauge, Terminal, Layers, CheckCircle2} from 'lucide-react';

interface BenchmarkMetric {
  label: string;
  value: string;
  detail: string;
}

const BENCHMARKS: BenchmarkMetric[] = [
  {
    label: '15,000-Record Batch Seed',
    value: '2,847.62 ms',
    detail: '5,267.57 records/sec via SEQUENCE (allocationSize=100) + JDBC batch_size=100',
  },
  {
    label: 'JPQL Filtered Search (Page 0)',
    value: '47.43 ms',
    detail: '1,303 matching rows across category, price band, active flag & escaped LIKE',
  },
  {
    label: 'JPQL Deep Pagination (Page 250)',
    value: '117.51 ms',
    detail: 'Constructor projection ProductSummaryDto at offset 5,000 (size=20)',
  },
  {
    label: 'JPQL Aggregate Statistics',
    value: '66.17 ms',
    detail: 'COUNT / SUM / MIN / MAX / AVG across 15,000 products and 10 categories',
  },
];

const ENDPOINTS = [
  {method: 'GET', path: '/api/v1/products?category=electronics&minPrice=25&maxPrice=450&keyword=pro', desc: 'Parameterized JPQL search & DTO projection'},
  {method: 'POST', path: '/api/v1/products', desc: 'Validated product creation with unique SKU constraint'},
  {method: 'GET', path: '/api/v1/categories/statistics', desc: 'JPQL aggregate price & count analytics'},
  {method: 'GET', path: '/api/v1/catalogue/benchmarks', desc: 'Latest System.nanoTime() benchmark report'},
];

export default function App() {
  const [selectedTab, setSelectedTab] = useState<'benchmarks' | 'security' | 'endpoints'>('benchmarks');

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 px-6 py-10">
      <div className="max-w-5xl mx-auto space-y-8">
        <header className="border border-slate-800 bg-slate-900/70 rounded-xl p-6 space-y-3">
          <div className="flex items-center gap-2 text-emerald-400 text-sm font-medium">
            <Database className="w-4 h-4" />
            <span>Java 21 · Spring Boot 3.4 · Spring Data JPA · Hibernate 6</span>
          </div>
          <h1 className="text-3xl font-semibold tracking-tight text-white">
            E-Commerce Product Catalogue JPA Engine
          </h1>
          <p className="text-slate-300 text-sm leading-relaxed max-w-3xl">
            Normalized <code className="text-emerald-300">Category</code> and{' '}
            <code className="text-emerald-300">Product</code> entities, custom parameterized JPQL projections,
            15,000-record JDBC batch seeding with <code className="text-emerald-300">System.nanoTime()</code>{' '}
            instrumentation, strict input/config hardening, and least-privilege Docker + CI packaging.
          </p>
          <div className="pt-2 flex flex-wrap gap-3 text-xs">
            <div className="flex items-center gap-2 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 font-mono text-slate-200">
              <Terminal className="w-3.5 h-3.5 text-emerald-400" />
              <span>mvn -B test package</span>
            </div>
            <div className="flex items-center gap-2 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 font-mono text-slate-200">
              <Terminal className="w-3.5 h-3.5 text-sky-400" />
              <span>docker compose up --build</span>
            </div>
          </div>
        </header>

        <nav className="flex gap-2 border-b border-slate-800 pb-3">
          <button
            type="button"
            onClick={() => setSelectedTab('benchmarks')}
            className={`px-4 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-2 ${
              selectedTab === 'benchmarks'
                ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/30'
                : 'text-slate-400 hover:text-slate-200 border border-transparent'
            }`}
          >
            <Gauge className="w-4 h-4" />
            15K Benchmarks
          </button>
          <button
            type="button"
            onClick={() => setSelectedTab('security')}
            className={`px-4 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-2 ${
              selectedTab === 'security'
                ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/30'
                : 'text-slate-400 hover:text-slate-200 border border-transparent'
            }`}
          >
            <ShieldCheck className="w-4 h-4" />
            Security Hardening
          </button>
          <button
            type="button"
            onClick={() => setSelectedTab('endpoints')}
            className={`px-4 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-2 ${
              selectedTab === 'endpoints'
                ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/30'
                : 'text-slate-400 hover:text-slate-200 border border-transparent'
            }`}
          >
            <Layers className="w-4 h-4" />
            REST & JPQL API
          </button>
        </nav>

        {selectedTab === 'benchmarks' && (
          <section className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {BENCHMARKS.map((item) => (
              <div
                key={item.label}
                className="border border-slate-800 bg-slate-900/60 rounded-xl p-5 space-y-2"
              >
                <div className="text-xs uppercase tracking-wider text-slate-400">{item.label}</div>
                <div className="text-2xl font-semibold text-emerald-300 font-mono">{item.value}</div>
                <p className="text-xs text-slate-300 leading-relaxed">{item.detail}</p>
              </div>
            ))}
          </section>
        )}

        {selectedTab === 'security' && (
          <section className="border border-slate-800 bg-slate-900/60 rounded-xl p-6 space-y-3 text-sm text-slate-300">
            {[
              'Startup ConfigurationSecurityValidator rejects hardcoded credentials, secret-like tokens, and weak production DB passwords.',
              'SafeCatalogueText and InputSecurityValidator reject CR/LF, ISO control characters, and HTML angle brackets across JSON bodies and query parameters.',
              'Parameterized JPQL queries escape LIKE wildcards and validate sortBy against an explicit field allowlist.',
              'GlobalExceptionHandler returns structured ApiErrorResponse JSON without leaking stack traces or SQL internals.',
              'Non-root Docker user (10001:10001), read-only rootfs, cap_drop ALL, no-new-privileges, and contents:read CI workflow.',
            ].map((point) => (
              <div key={point} className="flex items-start gap-3">
                <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
                <span>{point}</span>
              </div>
            ))}
          </section>
        )}

        {selectedTab === 'endpoints' && (
          <section className="border border-slate-800 bg-slate-900/60 rounded-xl divide-y divide-slate-800">
            {ENDPOINTS.map((ep) => (
              <div key={ep.path} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                <div className="flex items-center gap-3 font-mono text-xs">
                  <span className="px-2 py-1 rounded bg-emerald-500/15 text-emerald-300 border border-emerald-500/30">
                    {ep.method}
                  </span>
                  <span className="text-slate-100 break-all">{ep.path}</span>
                </div>
                <span className="text-xs text-slate-400">{ep.desc}</span>
              </div>
            ))}
          </section>
        )}
      </div>
    </div>
  );
}
