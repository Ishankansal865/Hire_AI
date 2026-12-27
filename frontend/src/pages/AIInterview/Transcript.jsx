import { useParams } from 'react-router-dom';
import { interviewsApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { Badge, Card, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import QAList from '../../components/QAList.jsx';
import IntegrityReport from '../../components/IntegrityReport.jsx';

export default function Transcript() {
  const { id } = useParams();
  const { data: t, error, loading, reload } = useLoad(() => interviewsApi.transcript(id), [id], {
    interval: 5000, shouldPoll: d => d.status === 'IN_PROGRESS',
  });

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  return (
    <>
      <PageHeader title={`Interview: ${t.candidateName}`} subtitle={t.jobTitle}
        back={{ to: '/interviews', label: 'AI Interview' }} actions={<Badge value={t.status} />} />
      {t.status === 'IN_PROGRESS' && <div className="alert alert-info"><span className="spinner spinner-inline" /> The interview is happening now. This page updates automatically.</div>}
      <IntegrityReport questions={t.questions} />
      <Card title="🎤 Transcript"><QAList questions={t.questions} /></Card>
    </>
  );
}
