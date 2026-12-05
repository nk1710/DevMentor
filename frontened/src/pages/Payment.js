import React, { useEffect, useRef, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { createOrder, errorMessage, getQuote, verifyPayment } from '../services/api';
import { getCurrentUser } from '../utils/auth';

const rupees = (paise) => `₹${(paise / 100).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

const loadRazorpay = () => new Promise(resolve => {
  if (window.Razorpay) { resolve(true); return; }
  const script = document.createElement('script');
  script.src = 'https://checkout.razorpay.com/v1/checkout.js';
  script.onload = () => resolve(true);
  script.onerror = () => resolve(false);
  document.body.appendChild(script);
});

function Payment() {
  const { slotId, mentorId } = useParams();
  const navigate = useNavigate();
  const user = getCurrentUser();

  const [quote, setQuote] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [paying, setPaying] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [error, setError] = useState('');
  const finishing = useRef(false);

  useEffect(() => {
    getQuote(slotId)
      .then(res => setQuote(res.data))
      .catch(err => setLoadError(errorMessage(err, 'This slot is no longer available.')));
  }, [slotId]);

  const onPaid = async (response) => {
    if (finishing.current) return;
    finishing.current = true;
    setVerifying(true);
    try {
      const res = await verifyPayment(response.razorpay_order_id, response.razorpay_payment_id, response.razorpay_signature);
      navigate('/payment-success', {
        replace: true,
        state: { paymentId: res.data.paymentId, bookingId: res.data.bookingId, amount: res.data.amount, quote }
      });
    } catch (err) {
      // 409 = paid but slot was taken: the server has already refunded (or queued a manual refund).
      setError(errorMessage(err, 'We could not confirm your booking. If money was debited, it will be refunded automatically. Please check your dashboard or contact support.'));
      setVerifying(false);
      setPaying(false);
      finishing.current = false;
    }
  };

  const handlePayment = async () => {
    setPaying(true);
    setError('');
    if (!(await loadRazorpay())) {
      setError('Payment gateway failed to load. Please check your connection and try again.');
      setPaying(false);
      return;
    }
    try {
      const { data: order } = await createOrder(mentorId, slotId);
      const razor = new window.Razorpay({
        key: order.keyId,
        amount: order.amount,
        currency: order.currency,
        order_id: order.orderId,
        name: 'DevMentor',
        description: `Session with ${order.mentorName} on ${order.date} ${order.startTime}`,
        handler: onPaid,
        modal: { ondismiss: () => setPaying(false) },
        prefill: { name: user?.name, email: user?.email },
        notes: { slotId: String(order.slotId) },
        theme: { color: '#6366f1' }
      });
      razor.on('payment.failed', (r) => {
        setError(`Payment failed: ${r?.error?.description || 'Unknown error'}. No money was taken; you can try again.`);
        setPaying(false);
      });
      razor.open();
    } catch (err) {
      setError(errorMessage(err, 'Failed to start payment.'));
      setPaying(false);
    }
  };

  if (loadError) return (
    <div className="min-h-screen bg-[#0f172a] flex items-center justify-center px-6">
      <div className="text-center">
        <div className="text-5xl mb-4">😔</div>
        <h2 className="text-white text-2xl font-bold mb-2">Slot not available</h2>
        <p className="text-slate-400 mb-6">{loadError}</p>
        <button onClick={() => navigate(`/mentor/${mentorId}`)}
          className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold text-white">
          View other slots
        </button>
      </div>
    </div>
  );

  if (!quote) return (
    <div className="min-h-screen bg-[#0f172a] flex items-center justify-center">
      <div className="text-white text-xl">Loading...</div>
    </div>
  );

  return (
    <div className="min-h-screen bg-[#0f172a] text-white">
      <div className="max-w-2xl mx-auto px-6 py-16">
        <h1 className="text-3xl font-bold mb-8 text-center">Complete Booking</h1>

        {error && (
          <div className="bg-red-500/20 border border-red-500/50 text-red-400 px-4 py-3 rounded-xl mb-4 text-sm" role="alert">{error}</div>
        )}

        <div className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 mb-6">
          <h2 className="text-xl font-semibold mb-6">Order Summary</h2>

          <div className="flex items-center gap-4 mb-6 pb-6 border-b border-slate-700">
            <div className="w-14 h-14 rounded-xl bg-indigo-600 flex items-center justify-center text-2xl font-bold">
              {quote.mentorName?.charAt(0)}
            </div>
            <div>
              <p className="font-semibold text-lg">{quote.mentorName}</p>
              <p className="text-slate-400 text-sm">{quote.mentorSkills}</p>
            </div>
          </div>

          <div className="space-y-3 mb-6 text-slate-300">
            <div className="flex justify-between"><span>Date</span><span className="font-medium">{quote.date}</span></div>
            <div className="flex justify-between"><span>Time (IST)</span><span className="font-medium">{quote.startTime} - {quote.endTime}</span></div>
            <div className="flex justify-between"><span>Duration</span><span className="font-medium">{quote.durationMinutes} minutes</span></div>
          </div>

          <div className="border-t border-slate-700 pt-4 space-y-2">
            <div className="flex justify-between text-slate-400"><span>Session fee</span><span>{rupees(quote.baseAmount)}</span></div>
            <div className="flex justify-between text-slate-400"><span>GST (18%)</span><span>{rupees(quote.gstAmount)}</span></div>
            <div className="flex justify-between items-center pt-2 border-t border-slate-700">
              <span className="text-xl font-bold">Total</span>
              <span className="text-2xl font-bold text-indigo-400">{rupees(quote.totalAmount)}</span>
            </div>
          </div>
        </div>

        <button onClick={handlePayment} disabled={paying || verifying}
          className="w-full py-5 bg-indigo-600 rounded-2xl text-xl font-bold hover:bg-indigo-700 transition disabled:opacity-50">
          {verifying ? 'Confirming your booking...' : paying ? 'Processing...' : `Pay ${rupees(quote.totalAmount)} & Book`}
        </button>

        <p className="text-center text-slate-500 text-sm mt-4">
          Secure payment powered by Razorpay. Cancel 24+ hours before for a full refund (
          <a href="/refund-policy" className="text-indigo-400 hover:underline">refund policy</a>).
        </p>
      </div>
    </div>
  );
}

export default Payment;
