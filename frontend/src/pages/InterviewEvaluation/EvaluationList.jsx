import { Link } from 'react-router-dom';
import { evaluationsApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { date, score } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader, Person } from '../../components/ui.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

export default function EvaluationList() {
  const { data, error, loading, reload } = useLoad(evaluationsApi.list, [], { interval: 8000 });

  return (
    <>
      <PageHeader title="Interview Evaluation" eyebrow="Evaluation + Recommendation Agents"
        subtitle="🧪 The Evaluation Agent scores each interview (technical 40%, problem solving 25%, communication 20%, culture 15%). 🧑‍💼 The Recommendation Agent then makes a hiring call." />
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonTable rows={5} cols={8} /> : !data?.length ? (
        <Empty title="No interview reports yet" icon="clipboard">Reports appear here a few seconds after a candidate finishes the AI interview.</Empty>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead>
              <tr>
                <th>Candidate</th><th className="hide-sm">Job</th><th className="num">Interview</th>
                <th className="num hide-sm">Tech</th><th className="num hide-sm">Problem</th><th className="num hide-sm">Comm.</th><th className="num hide-sm">Culture</th>
                <th className="num">Composite</th><th>Recommendation</th><th className="hide-sm">Status</th>
              </tr>
            </thead>
            <tbody>
              {data.map(e => (
                <tr key={e.evaluationId}>
                  <td><Person name={e.candidateName} to={`/evaluations/${e.evaluationId}`} sub={date(e.createdAt)} /></td>
                  <td className="hide-sm">{e.jobTitle}</td>
                  <td className="num strong">{score(e.overallScore)}</td>
                  <td className="num hide-sm">{score(e.technicalScore)}</td>
                  <td className="num hide-sm">{score(e.problemSolvingScore)}</td>
                  <td className="num hide-sm">{score(e.communicationScore)}</td>
                  <td className="num hide-sm">{score(e.cultureFitScore)}</td>
                  <td className="num">{score(e.compositeScore)}</td>
                  <td>{e.decision ? <Badge value={e.decision} /> : <span className="muted small"><span className="spinner spinner-inline" /> pending</span>}</td>
                  <td className="hide-sm"><Badge value={e.applicationStatus} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
