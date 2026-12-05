import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { cancelBooking, errorMessage, getUserBookings } from '../services/api';
import { getCurrentUser } from '../utils/auth';
import { toast } from '../components/Toast';
import { badgeClass, formatDateTime, joinState, rupees, slotWindow, studentRefundPercent } from '../utils/session';

function UserDashboard() {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busyId, setBusyId] = useState(null);
  const navigate = useNavigate();
  const user = useMemo(() => getCurrentUser(), []);

  const loadBookings = useCallback(async () => {
    try {
      const res = await getUserBookings();
      setBookings(res.data || []);
      setError('');
    } catch (err) {
      setError(errorMessage(err, 'Failed to load bookings.'));
    }
    setLoading(false);
  }, []);

  useEffect(() => { loadBookings(); }, [loadBookings]);

  const handleCancel = async (b, start) => {
    const pct = studentRefundPercent(start);
    const refund = Math.round((b.amountPaid || 0) * pct / 100);
    const msg = pct > 0
      ? `Cancel this session? You will get a ${pct}% refund (${rupees(refund)}).`
      : 'Cancel this session? It starts in less than 12 hours, so no refund applies under our refund policy.';
    if (!window.confirm(msg)) return;
    setBusyId(b.id);
    try {
      await cancelBooking(b.id, 'Cancelled by student');
      toast.success('Booking cancelled.' + (refund > 0 ? ' Your refund has been initiated.' : ''));
      loadBookings();
    } catch (err) {
      toast.error(errorMessage(err, 'Could not cancel the booking.'));
    }
    setBusyId(null);
  };

  if (loading) return (
    <div className="min-h-screen bg-[#0f172a] flex items-center justify-center">
      <p className="text-white text-xl">Loading...</p>
    </div>
  );

  const stats = [
    { label: 'Total Bookings', value: bookings.length, icon: '📅' },
    { label: 'Upcoming', value: bookings.filter(b => b.status === 'CONFIRMED').length, icon: '✅' },
    { label: 'Completed', value: bookings.filter(b => b.status === 'COMPLETED').length, icon: '🎓' },
  ];

  return (
    <div className="min-h-screen bg-[#0f172a] text-white">
      <div className="max-w-4xl mx-auto px-6 py-12">
        <div className="flex flex-col sm:flex-row sm:justify-between sm:items-end gap-4 mb-8">
          <div>
            <h1 className="text-3xl font-bold mb-1">My Dashboard 📊</h1>
            <p className="text-slate-400">Welcome back, {user?.name} 👋</p>
          </div>
          <div className="flex gap-3">
            <button onClick={() => navigate('/edit-profile')} className="px-4 py-2 border border-slate-700 rounded-xl hover:border-indigo-500 transition">
              ✏️ Edit Profile
            </button>
            <button onClick={() => navigate('/mentors')} className="px-4 py-2 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition">
              Find Mentor
            </button>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-4 mb-10">
          {stats.map((stat, i) => (
            <div key={i} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700 text-center">
              <div className="text-3xl mb-2">{stat.icon}</div>
              <div className="text-3xl font-bold text-indigo-400 mb-1">{stat.value}</div>
              <div className="text-slate-400 text-sm">{stat.label}</div>
            </div>
          ))}
        </div>

        <h2 className="text-xl font-semibold mb-4">My Sessions</h2>

        {error && <div className="bg-red-500/20 border border-red-500/50 text-red-400 px-4 py-3 rounded-xl mb-4 text-sm">{error}</div>}

        {bookings.length === 0 ? (
          <div className="bg-slate-800/50 rounded-2xl p-12 border border-slate-700 text-center">
            <div className="text-5xl mb-4">📭</div>
            <p className="text-slate-400 text-lg mb-4">No bookings yet</p>
            <button onClick={() => navigate('/mentors')} className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition">
              Find a Mentor
            </button>
          </div>
        ) : (
          <div className="space-y-4">
            {bookings.map(b => {
              const win = b.slot ? slotWindow(b.slot) : null;
              const join = win ? joinState(win) : 'ended';
              const upcoming = b.status === 'CONFIRMED' && win && win.start > new Date();
              return (
                <div key={b.id} className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700">
                  <div className="flex justify-between items-start gap-4">
                    <div className="flex gap-4 items-center">
                      <div className="w-12 h-12 rounded-xl bg-indigo-600 flex items-center justify-center text-xl font-bold flex-shrink-0">
                        {b.mentor?.name?.charAt(0) || '?'}
                      </div>
                      <div>
                        <h3 className="font-semibold text-lg">{b.mentor?.name || 'Mentor'}</h3>
                        <p className="text-slate-400 text-sm">{b.mentor?.skills || ''}</p>
                        {win && <p className="text-slate-500 text-sm mt-1">📅 {formatDateTime(win.start)} – {b.slot.endTime} IST</p>}
                        {b.amountPaid > 0 && <p className="text-slate-500 text-xs mt-1">Paid {rupees(b.amountPaid)}</p>}
                        {b.status === 'CANCELLED' && b.refundAmount > 0 && (
                          <p className="text-xs mt-1 text-yellow-400">
                            Refund {rupees(b.refundAmount)}: {b.refundStatus === 'FAILED' ? 'being processed by our team' : 'initiated (5-7 business days)'}
                          </p>
                        )}
                      </div>
                    </div>
                    <span className={badgeClass(b.status)}>{b.status}</span>
                  </div>

                  {b.status === 'CONFIRMED' && (
                    <div className="mt-4 flex flex-col sm:flex-row gap-3">
                      {join === 'open' ? (
                        <button onClick={() => navigate(`/call/${b.roomId}`)}
                          className="flex-1 py-3 bg-green-600 rounded-xl hover:bg-green-700 transition font-semibold">
                          🎥 Join Video Call
                        </button>
                      ) : join === 'early' ? (
                        <div className="flex-1 py-3 text-center text-slate-400 text-sm border border-slate-700 rounded-xl">
                          Call opens 15 minutes before the start time
                        </div>
                      ) : null}
                      {upcoming && (
                        <button disabled={busyId === b.id} onClick={() => handleCancel(b, win.start)}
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
      </div>
    </div>
  );
}

export default UserDashboard;
