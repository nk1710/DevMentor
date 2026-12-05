import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    addSlot, cancelBooking, cancelCollegeSession, completeBooking, completeCollegeSession, confirmCollegeSession,
    deleteSlot, errorMessage, getMentorBookings, getMentorById, getMentorCollegeSessions, getMySlots
} from '../services/api';
import { getCurrentUser } from '../utils/auth';
import { toast } from '../components/Toast';
import { badgeClass, collegeWindow, formatDateTime, joinState, rupees, slotWindow } from '../utils/session';

const input = 'w-full bg-slate-900 border border-slate-700 rounded-xl px-4 py-3 text-white focus:outline-none focus:border-indigo-500';
const todayIST = () => new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' });

function MentorDashboard() {
    const navigate = useNavigate();
    const me = useMemo(() => getCurrentUser(), []);
    const [profile, setProfile] = useState(null);
    const [bookings, setBookings] = useState([]);
    const [collegeSessions, setCollegeSessions] = useState([]);
    const [slots, setSlots] = useState([]);
    const [slot, setSlot] = useState({ date: '', startTime: '', endTime: '' });
    const [adding, setAdding] = useState(false);
    const [busy, setBusy] = useState(null);
    const [activeTab, setActiveTab] = useState('bookings');
    const [error, setError] = useState('');

    const loadData = useCallback(async () => {
        const results = await Promise.allSettled([
            getMentorById(me.id), getMentorBookings(me.id), getMySlots(), getMentorCollegeSessions(me.id)
        ]);
        const [p, b, s, c] = results;
        if (p.status === 'fulfilled') setProfile(p.value.data);
        if (b.status === 'fulfilled') setBookings(b.value.data || []);
        if (s.status === 'fulfilled') setSlots(s.value.data || []);
        if (c.status === 'fulfilled') setCollegeSessions(c.value.data || []);
        const failed = results.find(r => r.status === 'rejected');
        setError(failed ? errorMessage(failed.reason, 'Some data could not be loaded.') : '');
    }, [me.id]);

    useEffect(() => { loadData(); }, [loadData]);

    const run = async (key, action, success) => {
        setBusy(key);
        try {
            await action();
            if (success) toast.success(success);
            await loadData();
        } catch (err) {
            toast.error(errorMessage(err));
        }
        setBusy(null);
    };

    const handleAddSlot = async (e) => {
        e.preventDefault();
        if (!slot.date || !slot.startTime || !slot.endTime) {
            toast.error('Please fill in the date, start time and end time.');
            return;
        }
        if (slot.endTime <= slot.startTime) {
            toast.error('End time must be after start time.');
            return;
        }
        setAdding(true);
        try {
            await addSlot(me.id, slot);
            toast.success('Slot added!');
            setSlot({ date: '', startTime: '', endTime: '' });
            loadData();
        } catch (err) {
            toast.error(errorMessage(err, 'Could not add the slot.'));
        }
        setAdding(false);
    };

    const earned = bookings
        .filter(b => b.status === 'COMPLETED')
        .reduce((sum, b) => sum + (b.baseAmount || 0), 0);
    const upcomingValue = bookings
        .filter(b => b.status === 'CONFIRMED')
        .reduce((sum, b) => sum + (b.baseAmount || 0), 0);

    const stats = [
        { label: 'Upcoming Sessions', value: bookings.filter(b => b.status === 'CONFIRMED').length, icon: '📅', color: 'text-indigo-400' },
        { label: 'Completed', value: bookings.filter(b => b.status === 'COMPLETED').length, icon: '✅', color: 'text-green-400' },
        { label: 'College Sessions', value: collegeSessions.filter(s => s.status !== 'CANCELLED').length, icon: '🏫', color: 'text-yellow-400' },
        { label: 'Earned (completed)', value: rupees(earned), sub: upcomingValue ? `+ ${rupees(upcomingValue)} upcoming` : null, icon: '💰', color: 'text-green-400' },
    ];

    const tabs = [
        { id: 'bookings', label: `👤 1:1 Bookings (${bookings.length})` },
        { id: 'slots', label: `🕐 My Slots (${slots.length})` },
        { id: 'college', label: `🏫 College Sessions (${collegeSessions.length})` },
    ];

    return (
        <div className="min-h-screen bg-[#0f172a] text-white">
            <div className="max-w-5xl mx-auto px-6 py-12">
                <div className="flex flex-col sm:flex-row sm:justify-between sm:items-end gap-4 mb-8">
                    <div>
                        <h1 className="text-3xl font-bold mb-1">Mentor Dashboard 🧑‍💻</h1>
                        <p className="text-slate-400">Welcome back, {me?.name} 👋</p>
                    </div>
                    <button onClick={() => navigate('/edit-profile')}
                        className="px-4 py-2 border border-slate-700 rounded-xl hover:border-indigo-500 transition self-start sm:self-auto">
                        ✏️ Edit Profile
                    </button>
                </div>

                {profile && profile.approved === false && (
                    <div className="bg-yellow-500/10 border border-yellow-500/40 text-yellow-300 px-4 py-3 rounded-xl mb-6 text-sm">
                        Your profile is under review. Students will see you once our team approves it. Meanwhile, complete your
                        profile and add slots.
                    </div>
                )}
                {profile && profile.isAvailable === false && (
                    <div className="bg-slate-800 border border-slate-600 text-slate-300 px-4 py-3 rounded-xl mb-6 text-sm">
                        You are marked as unavailable, so students cannot book you. Change this in Edit Profile.
                    </div>
                )}
                {error && <div className="bg-red-500/20 border border-red-500/50 text-red-400 px-4 py-3 rounded-xl mb-6 text-sm">{error}</div>}

                <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-10">
                    {stats.map((stat, i) => (
                        <div key={i} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700 text-center">
                            <div className="text-3xl mb-2">{stat.icon}</div>
                            <div className={`text-2xl font-bold ${stat.color} mb-1`}>{stat.value}</div>
                            <div className="text-slate-400 text-sm">{stat.label}</div>
                            {stat.sub && <div className="text-slate-500 text-xs mt-1">{stat.sub}</div>}
                        </div>
                    ))}
                </div>

                <form onSubmit={handleAddSlot} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700 mb-8">
                    <h2 className="text-xl font-semibold mb-1">➕ Add New Slot</h2>
                    <p className="text-slate-500 text-sm mb-4">Times are in IST. Slots can be 15 minutes to 4 hours long.</p>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 mb-4">
                        <label>
                            <span className="text-slate-400 text-sm mb-2 block">Date</span>
                            <input type="date" min={todayIST()} value={slot.date}
                                onChange={e => setSlot({ ...slot, date: e.target.value })} className={input} />
                        </label>
                        <label>
                            <span className="text-slate-400 text-sm mb-2 block">Start Time</span>
                            <input type="time" value={slot.startTime}
                                onChange={e => setSlot({ ...slot, startTime: e.target.value })} className={input} />
                        </label>
                        <label>
                            <span className="text-slate-400 text-sm mb-2 block">End Time</span>
                            <input type="time" value={slot.endTime}
                                onChange={e => setSlot({ ...slot, endTime: e.target.value })} className={input} />
                        </label>
                    </div>
                    <button type="submit" disabled={adding}
                        className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold disabled:opacity-50">
                        {adding ? 'Adding...' : 'Add Slot'}
                    </button>
                </form>

                <div className="flex flex-wrap gap-3 mb-6">
                    {tabs.map(t => (
                        <button key={t.id} onClick={() => setActiveTab(t.id)}
                            className={`px-5 py-3 rounded-xl text-sm font-medium transition ${activeTab === t.id
                                ? 'bg-indigo-600 text-white' : 'bg-slate-800 text-slate-400 hover:text-white'}`}>
                            {t.label}
                        </button>
                    ))}
                </div>

                {activeTab === 'slots' && (
                    <div className="space-y-4">
                        {slots.length === 0 ? (
                            <Empty icon="📭" text="No upcoming slots" sub="Use the form above to add your first slot" />
                        ) : slots.map(s => {
                            return (
                                <div key={s.id} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700 flex justify-between items-center gap-4">
                                    <div>
                                        <p className="font-semibold text-lg">📅 {formatDateTime(slotWindow(s).start)}</p>
                                        <p className="text-slate-400 text-sm mt-1">⏰ {s.startTime} - {s.endTime} IST</p>
                                    </div>
                                    <div className="flex items-center gap-3">
                                        <span className={s.booked ? badgeClass('CANCELLED') : badgeClass('CONFIRMED')}>
                                            {s.booked ? 'Booked' : 'Available'}
                                        </span>
                                        {!s.booked && (
                                            <button disabled={busy === `slot-${s.id}`}
                                                onClick={() => window.confirm('Delete this slot?')
                                                    && run(`slot-${s.id}`, () => deleteSlot(s.id), 'Slot deleted')}
                                                className="text-red-400 text-sm hover:underline disabled:opacity-50">
                                                Delete
                                            </button>
                                        )}
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                )}

                {activeTab === 'bookings' && (
                    <div className="space-y-4">
                        {bookings.length === 0 ? (
                            <Empty icon="📭" text="No bookings yet" sub="Bookings appear here when students pay for your slots" />
                        ) : bookings.map(b => {
                            const win = slotWindow(b.slot);
                            const join = joinState(win);
                            const started = win.start <= new Date();
                            return (
                                <div key={b.id} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700">
                                    <div className="flex justify-between items-start gap-4">
                                        <div>
                                            <h3 className="font-semibold text-lg">👤 {b.user?.name}</h3>
                                            <p className="text-slate-400 text-sm mt-1">📅 {formatDateTime(win.start)} – {b.slot?.endTime} IST</p>
                                            {b.baseAmount > 0 && <p className="text-slate-500 text-xs mt-1">Session fee {rupees(b.baseAmount)}</p>}
                                        </div>
                                        <span className={badgeClass(b.status)}>{b.status}</span>
                                    </div>
                                    {b.status === 'CONFIRMED' && (
                                        <div className="mt-4 flex flex-col sm:flex-row gap-3">
                                            {join === 'open' && (
                                                <button onClick={() => navigate(`/call/${b.roomId}`)}
                                                    className="flex-1 py-3 bg-green-600 rounded-xl hover:bg-green-700 transition font-semibold">
                                                    🎥 Start Session
                                                </button>
                                            )}
                                            {join === 'early' && (
                                                <div className="flex-1 py-3 text-center text-slate-400 text-sm border border-slate-700 rounded-xl">
                                                    Call opens 15 minutes before the start time
                                                </div>
                                            )}
                                            {started && (
                                                <button disabled={busy === `b-${b.id}`}
                                                    onClick={() => run(`b-${b.id}`, () => completeBooking(b.id), 'Marked as completed')}
                                                    className="px-5 py-3 bg-blue-600 rounded-xl hover:bg-blue-700 transition font-semibold disabled:opacity-50">
                                                    ✔ Mark Completed
                                                </button>
                                            )}
                                            {!started && (
                                                <button disabled={busy === `b-${b.id}`}
                                                    onClick={() => window.confirm('Cancel this session? The student will get a full refund.')
                                                        && run(`b-${b.id}`, () => cancelBooking(b.id, 'Cancelled by mentor'), 'Booking cancelled and refunded')}
                                                    className="px-5 py-3 border border-red-500/50 text-red-400 rounded-xl hover:bg-red-500/10 transition disabled:opacity-50">
                                                    Cancel
                                                </button>
                                            )}
                                        </div>
                                    )}
                                </div>
                            );
                        })}
                    </div>
                )}

                {activeTab === 'college' && (
                    <div className="space-y-4">
                        {collegeSessions.length === 0 ? (
                            <Empty icon="🏫" text="No college sessions yet" sub="When a college requests a session with you, it will show up here" />
                        ) : collegeSessions.map(s => {
                            const win = collegeWindow(s);
                            const join = joinState(win);
                            const started = win.start <= new Date();
                            return (
                                <div key={s.id} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700">
                                    <div className="flex justify-between items-start mb-4 gap-4">
                                        <div>
                                            <h3 className="font-bold text-lg">🏫 {s.college?.name}</h3>
                                            <p className="text-indigo-400 font-medium mt-1">📚 {s.topic}</p>
                                            <p className="text-slate-400 text-sm mt-1">📅 {formatDateTime(win.start)} IST · {s.durationMinutes || 60} min</p>
                                            <p className="text-slate-400 text-sm">👥 Max {s.maxStudents} students{s.sessionType ? ` · 📺 ${s.sessionType}` : ''}</p>
                                        </div>
                                        <span className={badgeClass(s.status)}>{s.status}</span>
                                    </div>

                                    <div className="bg-slate-900 rounded-xl p-4 mb-4 border border-slate-700">
                                        <p className="text-indigo-400 text-sm font-medium mb-2">❓ Questions from the college</p>
                                        <p className="text-slate-300 text-sm whitespace-pre-line">{s.questions || 'No questions shared yet.'}</p>
                                    </div>

                                    <div className="flex flex-col sm:flex-row gap-3">
                                        {s.status === 'PENDING' && !started && (
                                            <>
                                                <button disabled={busy === `c-${s.id}`}
                                                    onClick={() => run(`c-${s.id}`, () => confirmCollegeSession(s.id), 'Session confirmed')}
                                                    className="flex-1 py-3 bg-green-600 rounded-xl hover:bg-green-700 transition font-semibold text-sm disabled:opacity-50">
                                                    ✅ Confirm Session
                                                </button>
                                                <button disabled={busy === `c-${s.id}`}
                                                    onClick={() => window.confirm('Decline this session request?')
                                                        && run(`c-${s.id}`, () => cancelCollegeSession(s.id), 'Session declined')}
                                                    className="px-5 py-3 border border-red-500/50 text-red-400 rounded-xl hover:bg-red-500/10 transition text-sm disabled:opacity-50">
                                                    Decline
                                                </button>
                                            </>
                                        )}
                                        {s.status === 'CONFIRMED' && (
                                            <>
                                                {join === 'open' && (
                                                    <button onClick={() => navigate(`/call/${s.roomId}`)}
                                                        className="flex-1 py-3 bg-green-600 rounded-xl hover:bg-green-700 transition font-semibold text-sm">
                                                        🎥 Start Live Session
                                                    </button>
                                                )}
                                                {join === 'early' && (
                                                    <div className="flex-1 py-3 text-center text-slate-400 text-sm border border-slate-700 rounded-xl">
                                                        Call opens 15 minutes before the start time
                                                    </div>
                                                )}
                                                {started ? (
                                                    <button disabled={busy === `c-${s.id}`}
                                                        onClick={() => run(`c-${s.id}`, () => completeCollegeSession(s.id), 'Session marked complete')}
                                                        className="px-5 py-3 bg-blue-600 rounded-xl hover:bg-blue-700 transition font-semibold text-sm disabled:opacity-50">
                                                        ✔ Complete
                                                    </button>
                                                ) : (
                                                    <button disabled={busy === `c-${s.id}`}
                                                        onClick={() => window.confirm('Cancel this confirmed session?')
                                                            && run(`c-${s.id}`, () => cancelCollegeSession(s.id), 'Session cancelled')}
                                                        className="px-5 py-3 border border-red-500/50 text-red-400 rounded-xl hover:bg-red-500/10 transition text-sm disabled:opacity-50">
                                                        Cancel
                                                    </button>
                                                )}
                                            </>
                                        )}
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                )}
            </div>
        </div>
    );
}

function Empty({ icon, text, sub }) {
    return (
        <div className="bg-slate-800/50 rounded-2xl p-12 border border-slate-700 text-center">
            <div className="text-5xl mb-4">{icon}</div>
            <p className="text-slate-400">{text}</p>
            {sub && <p className="text-slate-500 text-sm mt-2">{sub}</p>}
        </div>
    );
}

export default MentorDashboard;
