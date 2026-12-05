import React, { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { getUserBookings } from '../services/api';

function PaymentSuccess() {
  const { state } = useLocation();
  const navigate = useNavigate();
  const [booking, setBooking] = useState(null);

  useEffect(() => {
    if (state?.bookingId) {
      const q = state.quote || {};
      setBooking({
        bookingId: state.bookingId, paymentId: state.paymentId, amount: state.amount,
        mentorName: q.mentorName, date: q.date, startTime: q.startTime, endTime: q.endTime
      });
      return;
    }
    // Page refreshed: show the most recent booking instead.
    getUserBookings().then(res => {
      const latest = (res.data || [])[0];
      if (latest) {
        setBooking({
          bookingId: latest.id, paymentId: latest.paymentId, amount: latest.amountPaid,
          mentorName: latest.mentor?.name, date: latest.slot?.date,
          startTime: latest.slot?.startTime, endTime: latest.slot?.endTime
        });
      }
    }).catch(() => {});
  }, [state]);

  const row = (label, value, cls = '') => value ? (
    <div className="flex justify-between gap-4">
      <span className="text-slate-400">{label}</span>
      <span className={`font-medium text-right ${cls}`}>{value}</span>
    </div>
  ) : null;

  return (
    <div className="min-h-screen bg-[#0f172a] text-white flex items-center justify-center px-6">
      <div className="bg-slate-800/50 rounded-2xl p-12 border border-slate-700 text-center max-w-md w-full">
        <div className="text-6xl mb-6">🎉</div>
        <h1 className="text-3xl font-bold mb-3">Booking Confirmed!</h1>
        <p className="text-slate-400 mb-8">A confirmation has been sent to your email.</p>

        {booking && (
          <div className="bg-slate-900 rounded-xl p-6 mb-8 text-left space-y-3">
            {row('Mentor', booking.mentorName)}
            {row('Date', booking.date)}
            {row('Time (IST)', booking.startTime && `${booking.startTime} - ${booking.endTime}`)}
            {row('Booking ID', booking.bookingId && `#${booking.bookingId}`, 'text-indigo-400 text-xs')}
            {row('Payment ID', booking.paymentId, 'text-green-400 text-xs break-all')}
            {row('Amount Paid', booking.amount && `₹${(booking.amount / 100).toFixed(2)}`)}
          </div>
        )}

        <p className="text-slate-500 text-sm mb-6">You can join the call from your dashboard 15 minutes before it starts.</p>
        <button onClick={() => navigate('/user-dashboard')}
          className="w-full py-4 bg-indigo-600 rounded-xl font-semibold hover:bg-indigo-700 transition">
          Go to Dashboard
        </button>
      </div>
    </div>
  );
}

export default PaymentSuccess;
