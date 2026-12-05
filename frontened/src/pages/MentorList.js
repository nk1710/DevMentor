import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { errorMessage, getAllMentors, searchMentorBySkill } from '../services/api';

function MentorList() {
  const [mentors, setMentors] = useState([]);
  const [skill, setSkill] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const load = useCallback(async (query) => {
    setLoading(true);
    setError('');
    try {
      const res = query ? await searchMentorBySkill(query) : await getAllMentors();
      setMentors(res.data || []);
    } catch (err) {
      setMentors([]);
      setError(errorMessage(err, 'Could not load mentors.'));
    }
    setLoading(false);
  }, []);

  useEffect(() => { load(''); }, [load]);

  return (
    <div className="min-h-screen bg-[#0f172a] text-white">
      <div className="max-w-6xl mx-auto px-6 py-12">
        <h1 className="text-3xl font-bold mb-2">Find a Mentor 🔍</h1>
        <p className="text-slate-400 mb-8">Connect with expert developers for 1-on-1 sessions</p>

        <form className="flex flex-col sm:flex-row gap-4 mb-10"
          onSubmit={(e) => { e.preventDefault(); load(skill.trim()); }}>
          <input
            className="flex-1 bg-slate-800 border border-slate-700 rounded-xl px-4 py-3 text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500"
            placeholder="Search by skill (Java, React, DSA...)"
            aria-label="Search by skill"
            maxLength={100}
            value={skill}
            onChange={(e) => setSkill(e.target.value)}
          />
          <button type="submit"
            className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">
            Search
          </button>
          <button type="button"
            onClick={() => { setSkill(''); load(''); }}
            className="px-6 py-3 border border-slate-700 rounded-xl hover:border-indigo-500 transition">
            Reset
          </button>
        </form>

        {error && (
          <div className="bg-red-500/20 border border-red-500/50 text-red-400 px-4 py-3 rounded-xl mb-6 text-sm">{error}</div>
        )}

        {loading ? (
          <p className="text-slate-400 text-center py-20">Loading mentors...</p>
        ) : mentors.length === 0 ? (
          <div className="text-center py-20">
            <div className="text-5xl mb-4">🔍</div>
            <p className="text-slate-400 text-lg">No mentors found</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {mentors.map(mentor => (
              <div key={mentor.id}
                role="link"
                tabIndex={0}
                className="bg-slate-800/50 rounded-2xl p-6 border border-slate-700 hover:border-indigo-500 transition cursor-pointer"
                onClick={() => navigate(`/mentor/${mentor.id}`)}
                onKeyDown={(e) => e.key === 'Enter' && navigate(`/mentor/${mentor.id}`)}>

                <div className="flex items-center gap-4 mb-4">
                  <div className="w-14 h-14 rounded-xl bg-indigo-600 flex items-center justify-center text-2xl font-bold flex-shrink-0">
                    {mentor.name?.charAt(0).toUpperCase()}
                  </div>
                  <div>
                    <h3 className="font-bold text-lg">{mentor.name}</h3>
                    {mentor.designation && <p className="text-indigo-400 text-sm">{mentor.designation}</p>}
                  </div>
                </div>

                <div className="flex flex-wrap gap-2 mb-4">
                  {(mentor.skills?.split(',') ?? []).slice(0, 3).map((s, i) => (
                    <span key={i} className="bg-indigo-500/20 text-indigo-400 px-2 py-1 rounded-full text-xs">{s.trim()}</span>
                  ))}
                </div>

                <div className="space-y-1 mb-4">
                  {mentor.experience && <p className="text-slate-400 text-sm">💼 {mentor.experience}</p>}
                  <p className="text-slate-400 text-sm">
                    {mentor.rating ? `⭐ ${mentor.rating.toFixed(1)}` : '✨ New mentor'}
                    {mentor.totalSessions > 0 && ` · ${mentor.totalSessions} sessions`}
                  </p>
                  {mentor.isAvailable === false && <p className="text-yellow-400 text-sm">Not taking bookings right now</p>}
                </div>

                <div className="flex justify-between items-center">
                  <div>
                    <span className="text-indigo-400 font-bold text-lg">₹{mentor.pricePerHour}</span>
                    <span className="text-slate-500 text-sm">/hr</span>
                  </div>
                  <span className="px-4 py-2 bg-indigo-600 rounded-xl text-sm font-semibold">View Profile</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

export default MentorList;
