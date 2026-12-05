import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    deleteCollege, deleteMentor, deleteUser, errorMessage, getAllBookings, getAllCollegeSessions, getAllColleges,
    getAllMentorsAdmin, getAllUsers, getRefundIssues, markRefunded, setMentorApproval, updateBookingStatus,
    updateCollegeSessionStatus, upgradeCollegePlan
} from '../services/api';
import { logout } from '../utils/auth';
import { toast } from '../components/Toast';
import { rupees } from '../utils/session';

function AdminDashboard() {
    const navigate = useNavigate();
    const [activeTab, setActiveTab] = useState('overview');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [data, setData] = useState({ users: [], mentors: [], bookings: [], colleges: [], sessions: [], refunds: [] });
    const [planEdit, setPlanEdit] = useState({});

    const loadData = useCallback(async () => {
        setLoading(true);
        const keys = ['users', 'mentors', 'bookings', 'colleges', 'sessions', 'refunds'];
        const results = await Promise.allSettled([
            getAllUsers(), getAllMentorsAdmin(), getAllBookings(), getAllColleges(), getAllCollegeSessions(), getRefundIssues()
        ]);
        const next = {};
        const failed = [];
        results.forEach((r, i) => {
            if (r.status === 'fulfilled') next[keys[i]] = r.value.data || [];
            else { next[keys[i]] = []; failed.push(keys[i]); }
        });
        setData(next);
        setError(failed.length ? `Could not load: ${failed.join(', ')}.` : '');
        setLoading(false);
    }, []);

    useEffect(() => { loadData(); }, [loadData]);

    const runAction = async (action, message, confirmText) => {
        if (confirmText && !window.confirm(confirmText)) return;
        try {
            const res = await action();
            toast.success(typeof message === 'function' ? message(res) : message);
            loadData();
        } catch (err) {
            toast.error(errorMessage(err, 'Action failed'));
        }
    };

    const { users, mentors, bookings, colleges, sessions, refunds } = data;
    const pendingMentors = mentors.filter(m => m.approved === false);
    const failedBookingRefunds = bookings.filter(b => b.refundStatus === 'FAILED');
    const revenue = bookings.filter(b => b.status !== 'CANCELLED').reduce((s, b) => s + (b.amountPaid || 0), 0);

    const tabs = [
        { id: 'overview', label: 'Overview' },
        { id: 'mentors', label: `Mentors${pendingMentors.length ? ` (${pendingMentors.length} pending)` : ''}` },
        { id: 'bookings', label: 'Bookings' },
        { id: 'refunds', label: `Refund issues${refunds.length + failedBookingRefunds.length ? ` (${refunds.length + failedBookingRefunds.length})` : ''}` },
        { id: 'users', label: 'Users' },
        { id: 'colleges', label: 'Colleges' },
        { id: 'sessions', label: 'College Sessions' }
    ];

    const stats = [
        { label: 'Users', value: users.length },
        { label: 'Mentors', value: mentors.length },
        { label: 'Pending approvals', value: pendingMentors.length },
        { label: 'Bookings', value: bookings.length },
        { label: 'Gross bookings value', value: rupees(revenue) },
        { label: 'Colleges', value: colleges.length },
        { label: 'College sessions', value: sessions.length },
        { label: 'Refund issues', value: refunds.length + failedBookingRefunds.length }
    ];

    return (
        <div className="min-h-screen bg-[#0f172a] text-white md:flex">
            <aside className="md:w-64 bg-slate-900 border-b md:border-b-0 md:border-r border-slate-800 md:fixed md:h-full flex md:flex-col">
                <div className="p-6 border-b border-slate-800 hidden md:block">
                    <div onClick={() => navigate('/')} className="text-xl font-bold text-indigo-400 cursor-pointer">
                        Dev<span className="text-white">Mentor</span>
                    </div>
                    <p className="text-xs text-slate-500 mt-1">Admin Control</p>
                </div>
                <nav className="flex-1 p-4 flex md:flex-col gap-1 overflow-x-auto">
                    {tabs.map(tab => (
                        <button key={tab.id} onClick={() => setActiveTab(tab.id)}
                            className={`text-left px-4 py-3 rounded-xl text-sm transition whitespace-nowrap ${activeTab === tab.id
                                ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:bg-slate-800 hover:text-white'}`}>
                            {tab.label}
                        </button>
                    ))}
                </nav>
                <div className="p-4 md:border-t border-slate-800">
                    <button onClick={logout} className="text-left px-4 py-2 text-red-400 hover:text-red-300 text-sm">Logout</button>
                </div>
            </aside>

            <main className="md:ml-64 flex-1 p-6 md:p-8">
                <div className="flex items-center justify-between mb-8">
                    <div>
                        <h1 className="text-3xl font-bold">Admin Dashboard</h1>
                        <p className="text-slate-400 mt-1">Manage users, mentors, bookings, refunds and colleges.</p>
                    </div>
                    <button onClick={loadData} disabled={loading}
                        className="px-4 py-2 bg-slate-800 border border-slate-700 rounded-xl text-sm hover:bg-slate-700 disabled:opacity-50">
                        {loading ? 'Loading...' : 'Refresh'}
                    </button>
                </div>

                {error && <div className="mb-6 bg-red-500/10 border border-red-500/30 text-red-300 rounded-xl p-4">{error}</div>}

                {activeTab === 'overview' && (
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                        {stats.map(stat => (
                            <div key={stat.label} className="bg-slate-800/50 border border-slate-700 rounded-xl p-5">
                                <div className="text-2xl font-bold text-indigo-400">{stat.value}</div>
                                <div className="text-slate-400 text-sm mt-1">{stat.label}</div>
                            </div>
                        ))}
                    </div>
                )}

                {activeTab === 'mentors' && (
                    <DataTable emptyText="No mentors found" rows={[...mentors].sort((a, b) => (a.approved === false ? -1 : 1) - (b.approved === false ? -1 : 1))}
                        columns={['Name', 'Email', 'Skills', 'Price/hr', 'Status', 'Actions']}
                        renderRow={m => (
                            <tr key={m.id} className="border-t border-slate-800">
                                <Td>{m.name}<div className="text-slate-500 text-xs">{m.designation}</div></Td>
                                <Td>{m.email}</Td>
                                <Td>{m.skills}</Td>
                                <Td>₹{m.pricePerHour}</Td>
                                <Td><StatusPill status={m.approved === false ? 'PENDING' : 'APPROVED'} /></Td>
                                <Td>
                                    <div className="flex gap-2 flex-wrap">
                                        {m.approved === false ? (
                                            <ActionButton onClick={() => runAction(() => setMentorApproval(m.id, true), 'Mentor approved')}>Approve</ActionButton>
                                        ) : (
                                            <ActionButton onClick={() => runAction(() => setMentorApproval(m.id, false), 'Mentor hidden',
                                                `Hide ${m.name} from students? Existing bookings are not affected.`)}>Hide</ActionButton>
                                        )}
                                        <DangerButton onClick={() => runAction(() => deleteMentor(m.id),
                                            res => res.data?.result === 'DEACTIVATED' ? 'Mentor has history, so they were deactivated instead of deleted' : 'Mentor deleted',
                                            `Delete ${m.name}? Mentors with bookings are deactivated instead.`)}>Delete</DangerButton>
                                    </div>
                                </Td>
                            </tr>
                        )} />
                )}

                {activeTab === 'bookings' && (
                    <DataTable emptyText="No bookings found" rows={bookings}
                        columns={['#', 'Student', 'Mentor', 'Slot (IST)', 'Paid', 'Status', 'Actions']}
                        renderRow={b => (
                            <tr key={b.id} className="border-t border-slate-800">
                                <Td>{b.id}</Td>
                                <Td>{b.user?.name}<div className="text-slate-500 text-xs">{b.user?.email}</div></Td>
                                <Td>{b.mentor?.name}</Td>
                                <Td>{b.slot ? `${b.slot.date} ${b.slot.startTime}-${b.slot.endTime}` : 'N/A'}</Td>
                                <Td>
                                    {b.amountPaid ? rupees(b.amountPaid) : '—'}
                                    {b.refundAmount > 0 && <div className="text-xs text-yellow-400">Refund {rupees(b.refundAmount)} ({b.refundStatus})</div>}
                                </Td>
                                <Td><StatusPill status={b.status} /></Td>
                                <Td>
                                    {b.status === 'CONFIRMED' && (
                                        <div className="flex gap-2">
                                            <ActionButton onClick={() => runAction(() => updateBookingStatus(b.id, 'COMPLETED'), 'Marked completed')}>Complete</ActionButton>
                                            <DangerButton onClick={() => runAction(() => updateBookingStatus(b.id, 'CANCELLED'), 'Booking cancelled with full refund',
                                                'Cancel this booking and refund the student in full?')}>Cancel + refund</DangerButton>
                                        </div>
                                    )}
                                </Td>
                            </tr>
                        )} />
                )}

                {activeTab === 'refunds' && (
                    <div className="space-y-6">
                        <p className="text-slate-400 text-sm">
                            These refunds failed automatically. Refund them from the Razorpay dashboard, then mark them as done.
                        </p>
                        <DataTable emptyText="No failed checkout refunds" rows={refunds}
                            columns={['Payment', 'Student', 'Mentor', 'Amount', 'Actions']}
                            renderRow={p => (
                                <tr key={p.id} className="border-t border-slate-800">
                                    <Td>{p.paymentId}<div className="text-slate-500 text-xs">{p.orderId}</div></Td>
                                    <Td>{p.userName}<div className="text-slate-500 text-xs">{p.userEmail}</div></Td>
                                    <Td>{p.mentorName}</Td>
                                    <Td>{rupees(p.amount)}</Td>
                                    <Td><ActionButton onClick={() => runAction(() => markRefunded(p.id), 'Marked as refunded',
                                        'Have you refunded this payment in the Razorpay dashboard?')}>Mark refunded</ActionButton></Td>
                                </tr>
                            )} />
                        <DataTable emptyText="No failed cancellation refunds" rows={failedBookingRefunds}
                            columns={['Booking', 'Student', 'Payment', 'Refund due']}
                            renderRow={b => (
                                <tr key={b.id} className="border-t border-slate-800">
                                    <Td>#{b.id}</Td>
                                    <Td>{b.user?.name}<div className="text-slate-500 text-xs">{b.user?.email}</div></Td>
                                    <Td>{b.paymentId}</Td>
                                    <Td>{rupees(b.refundAmount)}</Td>
                                </tr>
                            )} />
                    </div>
                )}

                {activeTab === 'users' && (
                    <DataTable emptyText="No users found" rows={users} columns={['Name', 'Email', 'Role', 'Actions']}
                        renderRow={u => (
                            <tr key={u.id} className="border-t border-slate-800">
                                <Td>{u.name}</Td>
                                <Td>{u.email}</Td>
                                <Td>{u.role}</Td>
                                <Td>
                                    {u.role !== 'ADMIN' && (
                                        <DangerButton onClick={() => runAction(() => deleteUser(u.id), 'User deleted',
                                            `Delete ${u.name}? This cannot be undone.`)}>Delete</DangerButton>
                                    )}
                                </Td>
                            </tr>
                        )} />
                )}

                {activeTab === 'colleges' && (
                    <DataTable emptyText="No colleges found" rows={colleges}
                        columns={['Name', 'Email', 'Plan', 'Valid until', 'Set plan', 'Actions']}
                        renderRow={c => {
                            const edit = planEdit[c.id] || { plan: c.plan === 'NONE' ? 'BASIC' : c.plan, expiry: '' };
                            const setEdit = (patch) => setPlanEdit({ ...planEdit, [c.id]: { ...edit, ...patch } });
                            return (
                                <tr key={c.id} className="border-t border-slate-800">
                                    <Td>{c.name}<div className="text-slate-500 text-xs">{c.contactPerson} {c.phone}</div></Td>
                                    <Td>{c.email}</Td>
                                    <Td><StatusPill status={c.planActive ? c.plan : (c.plan === 'NONE' ? 'NO PLAN' : `${c.plan} (expired)`)} /></Td>
                                    <Td>{c.subscriptionExpiry || '—'}</Td>
                                    <Td>
                                        <div className="flex gap-2 items-center">
                                            <select value={edit.plan} onChange={e => setEdit({ plan: e.target.value })} aria-label="Plan"
                                                className="bg-slate-900 border border-slate-700 rounded-lg px-2 py-1 text-xs">
                                                {['BASIC', 'PRO', 'ENTERPRISE', 'NONE'].map(p => <option key={p}>{p}</option>)}
                                            </select>
                                            {edit.plan !== 'NONE' && (
                                                <input type="date" value={edit.expiry} onChange={e => setEdit({ expiry: e.target.value })} aria-label="Valid until"
                                                    className="bg-slate-900 border border-slate-700 rounded-lg px-2 py-1 text-xs" />
                                            )}
                                            <ActionButton onClick={() => {
                                                if (edit.plan !== 'NONE' && !edit.expiry) { toast.error('Choose the date the plan is valid until.'); return; }
                                                runAction(() => upgradeCollegePlan(c.id, edit.plan, edit.expiry || undefined), 'Plan updated');
                                            }}>Save</ActionButton>
                                        </div>
                                    </Td>
                                    <Td>
                                        <DangerButton onClick={() => runAction(() => deleteCollege(c.id), 'College deleted',
                                            `Delete ${c.name}? Colleges with sessions cannot be deleted.`)}>Delete</DangerButton>
                                    </Td>
                                </tr>
                            );
                        }} />
                )}

                {activeTab === 'sessions' && (
                    <DataTable emptyText="No college sessions found" rows={sessions}
                        columns={['College', 'Mentor', 'Topic', 'When (IST)', 'Status', 'Actions']}
                        renderRow={s => (
                            <tr key={s.id} className="border-t border-slate-800">
                                <Td>{s.college?.name}</Td>
                                <Td>{s.mentor?.name}</Td>
                                <Td>{s.topic}</Td>
                                <Td>{s.scheduledDate} {s.scheduledTime}</Td>
                                <Td><StatusPill status={s.status} /></Td>
                                <Td>
                                    <select value="" aria-label="Change status"
                                        onChange={e => e.target.value && runAction(() => updateCollegeSessionStatus(s.id, e.target.value), 'Status updated',
                                            `Set this session to ${e.target.value}?`)}
                                        className="bg-slate-900 border border-slate-700 rounded-lg px-2 py-1 text-xs">
                                        <option value="">Change status…</option>
                                        {['PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].filter(x => x !== s.status).map(x => <option key={x}>{x}</option>)}
                                    </select>
                                </Td>
                            </tr>
                        )} />
                )}
            </main>
        </div>
    );
}

function DataTable({ columns, rows, renderRow, emptyText }) {
    return (
        <div className="bg-slate-900/60 border border-slate-800 rounded-xl overflow-hidden">
            {rows.length === 0 ? (
                <div className="p-8 text-center text-slate-400">{emptyText}</div>
            ) : (
                <div className="overflow-x-auto">
                    <table className="w-full text-sm">
                        <thead className="bg-slate-800/80 text-slate-300">
                            <tr>{columns.map(c => <th key={c} className="text-left px-4 py-3 font-medium">{c}</th>)}</tr>
                        </thead>
                        <tbody>{rows.map(renderRow)}</tbody>
                    </table>
                </div>
            )}
        </div>
    );
}

function Td({ children }) {
    return <td className="px-4 py-3 text-slate-300 align-top">{children}</td>;
}

function StatusPill({ status }) {
    const s = String(status || 'PENDING');
    const color = /CONFIRMED|APPROVED|BASIC|PRO|ENTERPRISE/.test(s) && !s.includes('expired')
        ? 'bg-green-500/15 text-green-300'
        : /CANCELLED|expired/.test(s) ? 'bg-red-500/15 text-red-300'
            : s === 'COMPLETED' ? 'bg-blue-500/15 text-blue-300'
                : 'bg-yellow-500/15 text-yellow-300';
    return <span className={`px-3 py-1 rounded-full text-xs font-medium whitespace-nowrap ${color}`}>{s}</span>;
}

function ActionButton({ children, onClick }) {
    return <button onClick={onClick} className="px-3 py-1.5 bg-indigo-600 rounded-lg text-xs hover:bg-indigo-700 whitespace-nowrap">{children}</button>;
}

function DangerButton({ children, onClick }) {
    return <button onClick={onClick} className="px-3 py-1.5 bg-red-600/80 rounded-lg text-xs hover:bg-red-600 whitespace-nowrap">{children}</button>;
}

export default AdminDashboard;
