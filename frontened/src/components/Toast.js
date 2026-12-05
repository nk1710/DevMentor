import React, { useEffect, useState } from 'react';

const EVENT = 'devmentor:toast';
let nextId = 1;

/** Show a short notification. type: 'success' | 'error' | 'info' */
export const toast = (message, type = 'info') => {
    window.dispatchEvent(new CustomEvent(EVENT, { detail: { id: nextId++, message: String(message), type } }));
};
toast.success = (m) => toast(m, 'success');
toast.error = (m) => toast(m, 'error');

const STYLES = {
    success: 'bg-green-600/95 border-green-400',
    error: 'bg-red-600/95 border-red-400',
    info: 'bg-slate-800/95 border-slate-600'
};

export function Toaster() {
    const [items, setItems] = useState([]);

    useEffect(() => {
        const onToast = (e) => {
            const item = e.detail;
            setItems(prev => [...prev.slice(-3), item]);
            setTimeout(() => setItems(prev => prev.filter(i => i.id !== item.id)), item.type === 'error' ? 6000 : 3500);
        };
        window.addEventListener(EVENT, onToast);
        return () => window.removeEventListener(EVENT, onToast);
    }, []);

    return (
        <div className="fixed bottom-6 right-6 z-[100] flex flex-col gap-2 max-w-sm" role="status" aria-live="polite">
            {items.map(i => (
                <div key={i.id}
                    className={`text-white text-sm px-4 py-3 rounded-xl border shadow-lg ${STYLES[i.type] || STYLES.info}`}>
                    {i.message}
                </div>
            ))}
        </div>
    );
}
