import { Link, useParams } from 'react-router-dom';
import { evaluationsApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { pct, score } from '../../utils/format.js';
import { Badge, BulletList, Card, ErrorBox, PageHeader, ScoreBar, ScoreRing } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import QAList from '../../components/QAList.jsx';
import IntegrityReport from '../../components/IntegrityReport.jsx';
import { Radar } from '../../components/Charts.jsx';

export default function EvaluationDetail() {
  const { id } = useParams();
  const { data: d, error, loading, reload } = useLoad(() => evaluationsApi.get(id), [id], {
    interval: 3000, shouldPoll: x => !x.recommendation,
  });

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  const e = d.evaluation;
  const rec = d.recommendation;

  return (
    <>
      <PageHeader title={`Interview report: ${d.candidateName}`}
        subtitle={<><Link to={`/jobs/${d.jobId}`}>{d.jobTitle}</Link> · match score {score(d.matchScore)}</>}
        back={{ to: '/evaluations', label: 'Interview Evaluation' }}
        actions={<><Badge value={d.applicationStatus} /><Link className="btn btn-primary" to={`/applications/${d.applicationId}`}>Decide: hire / reject</Link></>} />

      <div className="layout-even">
        <Card title="Evaluation Agent" icon="clipboard">
          <div className="stack">
            <div className="radar-wrap">
              <Radar axes={[
                { label: 'Technical', value: e.technicalScore, weight: '40%' },
                { label: 'Problem solving', value: e.problemSolvingScore, weight: '25%' },
                { label: 'Communication', value: e.communicationScore, weight: '20%' },
                { label: 'Culture fit', value: e.cultureFitScore, weight: '15%' },
              ]} />
              <ScoreRing value={e.overallScore} label="Overall interview" size={96} />
            </div>
            {e.summary && <p>{e.summary}</p>}
            <div className="two-col">
              <div><h4>Strengths</h4><BulletList items={e.strengths} /></div>
              <div><h4>Weaknesses</h4><BulletList items={e.weaknesses} /></div>
            </div>
          </div>
        </Card>

        <Card title="Recommendation Agent" icon="sparkles" className={rec ? `card-decision decision-${rec.decision}` : ''}>
          {!rec ? <p className="muted"><span className="spinner spinner-inline" /> Writing the hiring recommendation…</p> : (
            <div className="stack">
              <div className="row gap center-y">
                <ScoreRing value={rec.compositeScore} label="Composite" />
                <div className="stack-sm">
                  <div className="row gap-sm"><Badge value={rec.decision} /><span className="muted small">Confidence {pct(rec.confidence)}</span></div>
                  <span className="muted small">35% match ({score(d.matchScore)}) + 65% interview ({score(e.overallScore)})</span>
                </div>
              </div>
              <p>{rec.reasoning}</p>
              <div className="two-col">
                <div><h4>Risks</h4><BulletList items={rec.risks} /></div>
                <div><h4>Next steps</h4><BulletList items={rec.nextSteps} /></div>
              </div>
              <p className="muted small">The AI can move at most one level away from the score-based decision. The final decision is always yours.</p>
            </div>
          )}
        </Card>
      </div>

      <IntegrityReport questions={d.questions} />

      <Card title="Question-by-question feedback" icon="mic"><QAList questions={d.questions} /></Card>
    </>
  );
}
