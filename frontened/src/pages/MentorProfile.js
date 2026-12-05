import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { errorMessage, fileUrl, getMentorById, getAvailableSlots } from '../services/api';
import { getCurrentUser } from '../utils/auth';

const minutesBetween = (start, end) => {
  const [sh, sm] = start.split(':').map(Number);
  const [eh, em] = end.split(':').map(Number);
  return (eh * 60 + em) - (sh * 60 + sm);
};

const formatDate = (iso) =>
  new Date(`${iso}T00:00:00`).toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });

function MentorProfile() {
  const { id } = useParams();
  const navigate = useNavigate();
  const user = getCurrentUser();
  const [mentor, setMentor] = useState(null);
  const [slots, setSlots] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    getMentorById(id).then(res => setMentor(res.data)).catch(err => setError(errorMessage(err, 'Failed to load mentor profile')));
    getAvailableSlots(id).then(res => setSlots(res.data || [])).catch(() => setSlots([]));
  }, [id]);

  const handleBookNow = (slotId) => {
    if (!user) {
      navigate(`/login?next=${encodeURIComponent(`/payment/${slotId}/${id}`)}`);
      return;
    }
    navigate(`/payment/${slotId}/${id}`);
  };

  if (error) return (
    <div className="min-h-screen bg-[#0f172a] flex items-center justify-center">
      <div className="text-center">
        <div className="text-5xl mb-4">⚠️</div>
        <h2 className="text-white text-2xl font-bold mb-2">Mentor not available</h2>
        <p className="text-slate-400 mb-6">{error}</p>
        <button onClick={() => navigate('/mentors')}
          className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">
          Back to Mentors
        </button>
      </div>
    </div>
  );

  if (!mentor) return (
    <div className="min-h-screen bg-[#0f172a] flex items-center justify-center">
      <div className="text-white text-xl">Loading...</div>
    </div>
  );

  const price = Number(mentor.pricePerHour) || 0;
  const canBook = !user || user.role === 'USER';

  return (
    <div className="min-h-screen bg-[#0f172a] text-white">
      <div className="max-w-5xl mx-auto px-6 py-12">
        <button onClick={() => navigate('/mentors')} className="text-slate-400 hover:text-white mb-6 text-sm">
          ← Back to Mentors
        </button>

        <div className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 mb-8">
          <div className="flex flex-col md:flex-row gap-8 items-start">
            <div className="w-28 h-28 rounded-2xl bg-indigo-600 flex items-center justify-center text-4xl font-bold flex-shrink-0">
              {mentor.name?.charAt(0).toUpperCase()}
            </div>

            <div className="flex-1">
              <h1 className="text-3xl font-bold mb-1">{mentor.name}</h1>
              {mentor.designation && <p className="text-indigo-400 text-lg mb-2">{mentor.designation}</p>}
              {mentor.location && <p className="text-slate-400 mb-3">📍 {mentor.location}</p>}
              {mentor.bio && <p className="text-slate-300 leading-relaxed mb-4 whitespace-pre-line">{mentor.bio}</p>}

              <div className="flex flex-wrap gap-2 mb-4">
                {(mentor.skills?.split(',') ?? []).map((skill, i) => (
                  <span key={i} className="bg-indigo-500/20 text-indigo-400 px-3 py-1 rounded-full text-sm">{skill.trim()}</span>
                ))}
              </div>

              <div className="flex gap-4">
                {fileUrl(mentor.linkedinUrl) && (
                  <a href={fileUrl(mentor.linkedinUrl)} target="_blank" rel="noopener noreferrer" className="text-blue-400 hover:underline text-sm">LinkedIn</a>
                )}
                {fileUrl(mentor.githubUrl) && (
                  <a href={fileUrl(mentor.githubUrl)} target="_blank" rel="noopener noreferrer" className="text-slate-400 hover:underline text-sm">GitHub</a>
                )}
                {fileUrl(mentor.resumeUrl) && (
                  <a href={fileUrl(mentor.resumeUrl)} target="_blank" rel="noopener noreferrer" className="text-green-400 hover:underline text-sm">Resume</a>
                )}
              </div>
            </div>

            <div className="bg-slate-900 rounded-2xl p-6 border border-slate-700 min-w-[200px] text-center">
              <div className="text-3xl font-bold text-indigo-400">{price > 0 ? `₹${price}` : 'Not set'}</div>
              <div className="text-slate-400 text-sm mb-4">per hour (+18% GST)</div>
              <div className="text-yellow-400 text-lg mb-2">{mentor.rating ? `⭐ ${mentor.rating.toFixed(1)}` : '✨ New mentor'}</div>
              {mentor.totalSessions > 0 && <div className="text-slate-400 text-sm">{mentor.totalSessions} sessions</div>}
              {mentor.experience && <div className="text-slate-400 text-sm mt-1">💼 {mentor.experience} experience</div>}
            </div>
          </div>
        </div>

        <div className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700">
          <h2 className="text-2xl font-bold mb-2">📅 Available Slots</h2>
          <p className="text-slate-500 text-sm mb-6">All times are in IST. The price depends on the slot length.</p>

          {mentor.isAvailable === false ? (
            <p className="text-yellow-400 text-center py-12">This mentor is not taking bookings right now.</p>
          ) : slots.length === 0 ? (
            <div className="text-center py-12">
              <p className="text-slate-400 text-lg">No slots available right now</p>
              <p className="text-slate-500 text-sm mt-2">Check back later!</p>
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {slots.map(slot => {
                const mins = minutesBetween(slot.startTime, slot.endTime);
                const slotPrice = Math.round(price * mins / 60 * 100) / 100;
                return (
                  <div key={slot.id}
                    className="bg-slate-900 rounded-xl p-5 border border-slate-700 flex justify-between items-center">
                    <div>
                      <p className="text-white font-semibold">📅 {formatDate(slot.date)}</p>
                      <p className="text-slate-400 text-sm mt-1">⏰ {slot.startTime} - {slot.endTime} ({mins} min)</p>
                      <p className="text-indigo-400 text-sm mt-1">₹{slotPrice.toFixed(2)} + GST</p>
                    </div>
                    {canBook && (
                      <button onClick={() => handleBookNow(slot.id)}
                        className="px-5 py-2 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">
                        Book Now
                      </button>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export default MentorProfile;
