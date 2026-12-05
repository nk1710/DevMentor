import React from 'react';

export const inputClass =
    'w-full bg-slate-900 border border-slate-700 rounded-xl px-4 py-3 text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500';

export const ROLES = [
    { id: 'USER', label: '👤 Student' },
    { id: 'MENTOR', label: '🧑‍💻 Mentor' },
    { id: 'COLLEGE', label: '🏫 College' }
];

export function RoleTabs({ value, onChange, label }) {
    return (
        <div className="mb-4">
            <span className="text-slate-400 text-sm mb-2 block">{label}</span>
            <div className="grid grid-cols-3 gap-2" role="radiogroup" aria-label={label}>
                {ROLES.map(r => (
                    <button key={r.id} type="button" role="radio" aria-checked={value === r.id}
                        onClick={() => onChange(r.id)}
                        className={`py-3 rounded-xl font-medium transition text-sm ${value === r.id
                            ? 'bg-indigo-600 text-white'
                            : 'bg-slate-900 text-slate-400 border border-slate-700'}`}>
                        {r.label}
                    </button>
                ))}
            </div>
        </div>
    );
}

export function Alert({ type = 'error', children }) {
    if (!children) return null;
    const cls = type === 'success'
        ? 'bg-green-500/20 border-green-500/50 text-green-300'
        : type === 'info'
            ? 'bg-indigo-500/20 border-indigo-500/50 text-indigo-200'
            : 'bg-red-500/20 border-red-500/50 text-red-400';
    return <div className={`border px-4 py-3 rounded-xl mb-4 text-sm ${cls}`} role="alert">{children}</div>;
}

export default function AuthLayout({ title, subtitle, children }) {
    return (
        <div className="min-h-screen bg-[#0f172a] flex items-center justify-center py-10 px-4">
            <div className="bg-slate-800/50 border border-slate-700 rounded-2xl p-8 w-full max-w-md">
                <div className="text-center mb-8">
                    <div className="text-3xl font-bold text-indigo-400 mb-2">Dev<span className="text-white">Mentor</span></div>
                    <h1 className="text-2xl font-bold text-white">{title}</h1>
                    {subtitle && <p className="text-slate-400 mt-1">{subtitle}</p>}
                </div>
                {children}
            </div>
        </div>
    );
}
