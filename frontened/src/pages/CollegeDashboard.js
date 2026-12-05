import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getCurrentUser } from '../utils/auth';
import {
    addCollegeSessionQuestions, bookCollegeSession, cancelCollegeSession, errorMessage,
    getAllMentors, getCollegeById, getCollegeSessions
} from '../services/api';
import { toast } from '../components/Toast';
import { badgeClass, collegeWindow, formatDateTime, joinState } from '../utils/session';

const input = 'w-full bg-slate-900 border border-slate-700 rounded-xl px-4 py-3 text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500';
const SUPPORT_EMAIL = process.env.REACT_APP_SUPPORT_EMAIL || 'colleges@devmentor.in';
const SUPPORT_PHONE = process.env.REACT_APP_SUPPORT_PHONE || '+91 6388992862';

const PLANS = [
    { name: 'BASIC', price: '₹9,999', features: ['2 live sessions / month', 'Up to 50 students per session', 'Share questions with the mentor', 'Email support'] },
    { name: 'PRO', price: '₹19,999', badge: 'Most Popular', features: ['4 live sessions / month', 'Up to 200 students per session', 'Share questions with the mentor', 'Priority support'] },
    { name: 'ENTERPRISE', price: '₹39,999', badge: 'Best Value', features: ['Unlimited sessions', 'Up to 1000 students per session', 'Share questions with the mentor', 'Dedicated account manager'] },
];

function CollegeDashboard() {
    const navigate = useNavigate();
    const user = useMemo(() => getCurrentUser(), []);

    const [college, setCollege] = useState(null);
    const [sessions, setSessions] = useState([]);
    const [mentors, setMentors] = useState([]);
    const [activeTab, setActiveTab] = useState('overview');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [busy, setBusy] = useState(false);

    const [bookForm, setBookForm] = useState({
        mentorId: '', topic: '', scheduledDate: '', scheduledTime: '', durationMinutes: 60, sessionType: 'LIVE', maxStudents: 50
    });
    const [questionsForm, setQuestionsForm] = useState({ sessionId: '', questions: '' });

    const loadData = useCallback(async () => {
        const [c, s, m] = await Promise.allSettled([getCollegeById(user.id), getCollegeSessions(user.id), getAllMentors()]);
        if (c.status === 'fulfilled') setCollege(c.value.data);
        if (s.status === 'fulfilled') setSessions(s.value.data || []);
        if (m.status === 'fulfilled') setMentors(m.value.data || []);
        const failed = [c, s, m].find(r => r.status === 'rejected');
        setError(failed ? errorMessage(failed.reason, 'Some data could not be loaded.') : '');
        setLoading(false);
    }, [user.id]);

    useEffect(() => { loadData(); }, [loadData]);

    const handleBookSession = async (e) => {
        e.preventDefault();
        const f = bookForm;
        if (!f.mentorId || !f.topic.trim() || !f.scheduledDate || !f.scheduledTime) {
            toast.error('Please choose a mentor and fill in the topic, date and time.');
            return;
        }
        setBusy(true);
        try {
            await bookCollegeSession(user.id, f.mentorId, {
                topic: f.topic.trim(), scheduledDate: f.scheduledDate, scheduledTime: f.scheduledTime,
                durationMinutes: Number(f.durationMinutes), sessionType: f.sessionType, maxStudents: Number(f.maxStudents)
            });
            toast.success('Session requested! The mentor will confirm it soon.');
            setBookForm({ ...bookForm, topic: '', scheduledDate: '', scheduledTime: '' });
            await loadData();
            setActiveTab('sessions');
        } catch (err) {
            toast.error(errorMessage(err, 'Booking failed.'));
        }
        setBusy(false);
    };

    const handleAddQuestions = async (e) => {
        e.preventDefault();
        if (!questionsForm.sessionId || !questionsForm.questions.trim()) {
            toast.error('Select a session and write your questions.');
            return;
        }
        setBusy(true);
        try {
            await addCollegeSessionQuestions(questionsForm.sessionId, questionsForm.questions);
            toast.success('Questions shared with the mentor.');
            setQuestionsForm({ sessionId: '', questions: '' });
            loadData();
        } catch (err) {
            toast.error(errorMessage(err));
        }
        setBusy(false);
    };

    const handleCancel = async (s) => {
        if (!window.confirm(`Cancel "${s.topic}"?`)) return;
        try {
            await cancelCollegeSession(s.id);
            toast.success('Session cancelled.');
            loadData();
        } catch (err) {
            toast.error(errorMessage(err));
        }
    };

    if (loading) return (
        <div className="min-h-screen bg-[#0f172a] flex items-center justify-center">
            <p className="text-white text-xl">Loading...</p>
        </div>
    );

    const planActive = college?.planActive;
    const openSessions = sessions.filter(s => s.status === 'PENDING' || s.status === 'CONFIRMED');
    const minDate = new Date(Date.now() + 86400000).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' });

    const tabs = [
        { id: 'overview', label: '📊 Overview' },
        { id: 'book', label: '📅 Book Session' },
        { id: 'sessions', label: `🎥 Sessions (${sessions.length})` },
        { id: 'questions', label: '❓ Questions' },
        { id: 'plans', label: '💎 Plans' },
    ];

    return (
        <div className="min-h-screen bg-[#0f172a] text-white">
            <div className="max-w-6xl mx-auto px-6 py-10">
                <div className="flex flex-col sm:flex-row sm:justify-between sm:items-end gap-4 mb-6">
                    <div>
                        <h1 className="text-3xl font-bold mb-1">College Portal 🏫</h1>
                        <p className="text-slate-400">Welcome, {college?.name} 👋</p>
                    </div>
                    <button onClick={() => navigate('/edit-profile')}
                        className="px-4 py-2 border border-slate-700 rounded-xl hover:border-indigo-500 transition self-start sm:self-auto">
                        ✏️ Edit Profile
                    </button>
                </div>

                {error && <div className="bg-red-500/20 border border-red-500/50 text-red-400 px-4 py-3 rounded-xl mb-6 text-sm">{error}</div>}
                {!planActive && (
                    <div className="bg-yellow-500/10 border border-yellow-500/40 text-yellow-300 px-4 py-3 rounded-xl mb-6 text-sm">
                        You don&apos;t have an active plan yet, so you can&apos;t book sessions. See <button className="underline" onClick={() => setActiveTab('plans')}>Plans</button> to activate one.
                    </div>
                )}

                <div className="flex flex-wrap gap-2 mb-8">
                    {tabs.map(t => (
                        <button key={t.id} onClick={() => setActiveTab(t.id)}
                            className={`px-4 py-2 rounded-xl text-sm font-medium transition ${activeTab === t.id
                                ? 'bg-indigo-600 text-white' : 'bg-slate-800 text-slate-400 hover:text-white'}`}>
                            {t.label}
                        </button>
                    ))}
                </div>

                {activeTab === 'overview' && (
                    <div>
                        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-8">
                            {[
                                { label: 'Plan', value: college?.plan === 'NONE' ? 'No plan' : college?.plan, icon: '💎', color: 'text-indigo-400' },
                                { label: 'Plan status', value: planActive ? 'Active' : 'Inactive', icon: planActive ? '✅' : '⏸️', color: planActive ? 'text-green-400' : 'text-yellow-400' },
                                { label: 'Valid until', value: college?.subscriptionExpiry || '—', icon: '📅', color: 'text-yellow-400' },
                                { label: 'Upcoming sessions', value: openSessions.length, icon: '🎥', color: 'text-green-400' },
                            ].map((stat, i) => (
                                <div key={i} className="bg-slate-800/50 rounded-2xl p-5 border border-slate-700">
                                    <div className="text-2xl mb-2">{stat.icon}</div>
                                    <div className={`text-xl font-bold ${stat.color} mb-1`}>{stat.value}</div>
                                    <div className="text-slate-400 text-sm">{stat.label}</div>
                                </div>
                            ))}
                        </div>
                        {planActive && college?.sessionsPerMonth && (
                            <p className="text-slate-400 text-sm mb-6">
                                Your plan includes {college.sessionsPerMonth} sessions per month and up to {college.maxStudents} students per session.
                            </p>
                        )}
                        <h2 className="text-xl font-semibold mb-4">Recent Sessions</h2>
                        {sessions.length === 0 ? (
                            <div className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 text-center">
                                <p className="text-slate-400">No sessions yet</p>
                                {planActive && (
                                    <button onClick={() => setActiveTab('book')}
                                        className="mt-4 px-6 py-2 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition text-sm">
                                        Book First Session
                                    </button>
                                )}
                            </div>
                        ) : sessions.slice(0, 3).map(s => (
                            <div key={s.id} className="bg-slate-800/50 rounded-xl p-4 border border-slate-700 mb-3 flex justify-between items-center">
                                <div>
                                    <p className="font-medium">{s.topic}</p>
                                    <p className="text-slate-400 text-sm">{formatDateTime(collegeWindow(s).start)} IST | {s.mentor?.name}</p>
                                </div>
                                <span className={badgeClass(s.status)}>{s.status}</span>
                            </div>
                        ))}
                    </div>
                )}

                {activeTab === 'book' && (
                    <form onSubmit={handleBookSession} className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 max-w-2xl space-y-4">
                        <h2 className="text-2xl font-bold">Book a Session 📅</h2>
                        <p className="text-slate-400 text-sm">Sessions must be booked at least 24 hours ahead. Times are in IST.</p>
                        <label className="block">
                            <span className="text-slate-400 text-sm mb-2 block">Mentor</span>
                            <select value={bookForm.mentorId} onChange={e => setBookForm({ ...bookForm, mentorId: e.target.value })} className={input}>
                                <option value="">-- Select Mentor --</option>
                                {mentors.filter(m => m.isAvailable !== false).map(m => (
                                    <option key={m.id} value={m.id}>{m.name} — {m.skills}</option>
                                ))}
                            </select>
                        </label>
                        <label className="block">
                            <span className="text-slate-400 text-sm mb-2 block">Topic</span>
                            <input maxLength={200} placeholder="e.g. Java Spring Boot Basics" value={bookForm.topic}
                                onChange={e => setBookForm({ ...bookForm, topic: e.target.value })} className={input} />
                        </label>
                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                            <label>
                                <span className="text-slate-400 text-sm mb-2 block">Date</span>
                                <input type="date" min={minDate} value={bookForm.scheduledDate}
                                    onChange={e => setBookForm({ ...bookForm, scheduledDate: e.target.value })} className={input} />
                            </label>
                            <label>
                                <span className="text-slate-400 text-sm mb-2 block">Time</span>
                                <input type="time" value={bookForm.scheduledTime}
                                    onChange={e => setBookForm({ ...bookForm, scheduledTime: e.target.value })} className={input} />
                            </label>
                            <label>
                                <span className="text-slate-400 text-sm mb-2 block">Duration</span>
                                <select value={bookForm.durationMinutes} onChange={e => setBookForm({ ...bookForm, durationMinutes: e.target.value })} className={input}>
                                    {[30, 60, 90, 120, 180, 240].map(d => <option key={d} value={d}>{d} min</option>)}
                                </select>
                            </label>
                        </div>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <label>
                                <span className="text-slate-400 text-sm mb-2 block">Session type</span>
                                <select value={bookForm.sessionType} onChange={e => setBookForm({ ...bookForm, sessionType: e.target.value })} className={input}>
                                    <option value="LIVE">🔴 Live Seminar</option>
                                    <option value="WORKSHOP">🛠️ Hands-on Workshop</option>
                                    <option value="QA">❓ Q&amp;A Session</option>
                                </select>
                            </label>
                            <label>
                                <span className="text-slate-400 text-sm mb-2 block">Max students{college?.maxStudents ? ` (plan limit ${college.maxStudents})` : ''}</span>
                                <input type="number" min="1" max={college?.maxStudents || 1000} value={bookForm.maxStudents}
                                    onChange={e => setBookForm({ ...bookForm, maxStudents: e.target.value })} className={input} />
                            </label>
                        </div>
                        <button type="submit" disabled={busy || !planActive}
                            className="w-full py-4 bg-indigo-600 rounded-xl font-semibold hover:bg-indigo-700 transition disabled:opacity-50">
                            {planActive ? (busy ? 'Booking...' : 'Request Session') : 'Activate a plan to book sessions'}
                        </button>
                    </form>
                )}

                {activeTab === 'sessions' && (
                    <div className="space-y-4">
                        {sessions.length === 0 ? (
                            <div className="bg-slate-800/50 rounded-2xl p-12 border border-slate-700 text-center">
                                <p className="text-slate-400">No sessions booked yet</p>
                            </div>
                        ) : sessions.map(s => {
                            const win = collegeWindow(s);
                            const join = joinState(win);
                            const future = win.start > new Date();
                            return (
                                <div key={s.id} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700">
                                    <div className="flex justify-between items-start gap-4">
                                        <div>
                                            <h3 className="font-bold text-lg">{s.topic}</h3>
                                            <p className="text-indigo-400 text-sm mt-1">🧑‍💻 {s.mentor?.name}</p>
                                            <p className="text-slate-400 text-sm mt-1">📅 {formatDateTime(win.start)} IST · {s.durationMinutes || 60} min</p>
                                            <p className="text-slate-400 text-sm">👥 Max {s.maxStudents} students{s.sessionType ? ` · ${s.sessionType}` : ''}</p>
                                            {s.questions && <p className="text-slate-500 text-sm mt-2 whitespace-pre-line">❓ {s.questions}</p>}
                                        </div>
                                        <span className={badgeClass(s.status)}>{s.status}</span>
                                    </div>
                                    <div className="mt-4 flex flex-col sm:flex-row gap-3">
                                        {s.status === 'CONFIRMED' && join === 'open' && (
                                            <button onClick={() => navigate(`/call/${s.roomId}`)}
                                                className="flex-1 py-3 bg-green-600 rounded-xl hover:bg-green-700 transition font-semibold">
                                                🎥 Join Live Session
                                            </button>
                                        )}
                                        {s.status === 'CONFIRMED' && join === 'early' && (
                                            <div className="flex-1 py-3 text-center text-slate-400 text-sm border border-slate-700 rounded-xl">
                                                Call opens 15 minutes before the start time
                                            </div>
                                        )}
                                        {s.status === 'PENDING' && (
                                            <div className="flex-1 py-3 text-center text-yellow-300 text-sm border border-yellow-500/30 rounded-xl">
                                                Waiting for the mentor to confirm
                                            </div>
                                        )}
                                        {(s.status === 'PENDING' || s.status === 'CONFIRMED') && future && (
                                            <button onClick={() => handleCancel(s)}
                                                className="px-5 py-3 border border-red-500/50 text-red-400 rounded-xl hover:bg-red-500/10 transition">
                                                Cancel
                                            </button>
                                        )}
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                )}

                {activeTab === 'questions' && (
                    <form onSubmit={handleAddQuestions} className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 max-w-2xl space-y-4">
                        <h2 className="text-2xl font-bold">Share Questions ❓</h2>
                        <p className="text-slate-400 text-sm">Send your students&apos; questions to the mentor ahead of the session.</p>
                        <select value={questionsForm.sessionId} onChange={e => setQuestionsForm({ ...questionsForm, sessionId: e.target.value })}
                            className={input} aria-label="Session">
                            <option value="">-- Select Session --</option>
                            {openSessions.map(s => <option key={s.id} value={s.id}>{s.topic} — {s.scheduledDate}</option>)}
                        </select>
                        <textarea rows={8} maxLength={2000} value={questionsForm.questions} aria-label="Questions"
                            onChange={e => setQuestionsForm({ ...questionsForm, questions: e.target.value })}
                            placeholder={'1. What is Spring Boot?\n2. How does dependency injection work?'} className={input} />
                        <p className="text-slate-500 text-xs text-right">{questionsForm.questions.length}/2000</p>
                        <button type="submit" disabled={busy}
                            className="w-full py-4 bg-indigo-600 rounded-xl font-semibold hover:bg-indigo-700 transition disabled:opacity-50">
                            Share Questions
                        </button>
                    </form>
                )}

                {activeTab === 'plans' && (
                    <div>
                        <h2 className="text-2xl font-bold mb-2">Subscription Plans 💎</h2>
                        <p className="text-slate-400 mb-8">
                            Current: <span className="text-indigo-400 font-bold">{college?.plan === 'NONE' ? 'No plan' : college?.plan}</span>
                            {college?.subscriptionExpiry && ` (valid until ${college.subscriptionExpiry})`}
                        </p>
                        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                            {PLANS.map(plan => (
                                <div key={plan.name}
                                    className={`bg-slate-800/50 rounded-2xl p-6 border-2 relative ${college?.plan === plan.name ? 'border-green-500' : 'border-slate-700'}`}>
                                    {plan.badge && (
                                        <div className="absolute -top-3 left-1/2 -translate-x-1/2 bg-indigo-600 text-white text-xs px-3 py-1 rounded-full font-medium">
                                            {plan.badge}
                                        </div>
                                    )}
                                    <h3 className="text-lg font-bold mb-1">{plan.name}</h3>
                                    <div className="mb-4">
                                        <span className="text-3xl font-bold text-indigo-400">{plan.price}</span>
                                        <span className="text-slate-500 text-sm">/month + GST</span>
                                    </div>
                                    {plan.features.map(f => (
                                        <p key={f} className="text-slate-300 text-sm mb-2 flex gap-2"><span className="text-green-400">✓</span>{f}</p>
                                    ))}
                                    <a href={`mailto:${SUPPORT_EMAIL}?subject=${encodeURIComponent(`${plan.name} plan for ${college?.name || 'our college'}`)}`}
                                        className="mt-4 block text-center w-full py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold text-sm">
                                        {college?.plan === plan.name ? 'Renew' : 'Contact to Upgrade'}
                                    </a>
                                </div>
                            ))}
                        </div>
                        <div className="mt-8 bg-slate-800/50 rounded-2xl p-6 border border-slate-700 text-center">
                            <p className="text-slate-300 mb-2">To activate or upgrade a plan, contact us. We&apos;ll send a GST invoice and activate it once paid.</p>
                            <p className="text-indigo-400 font-semibold text-lg">{SUPPORT_EMAIL}</p>
                            {SUPPORT_PHONE && <p className="text-slate-500 text-sm mt-1">{SUPPORT_PHONE}</p>}
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}

export default CollegeDashboard;
