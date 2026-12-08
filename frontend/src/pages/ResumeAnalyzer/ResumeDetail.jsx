import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { resumesApi } from '../../api/index.js';
import { downloadFile } from '../../api/client.js';
import { useLoad } from '../../hooks/useLoad.js';
import { dateTime } from '../../utils/format.js';
import { Card, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import { ResumeAnalysis } from '../../components/AnalysisViews.jsx';

export default function ResumeDetail() {
  const { id } = useParams();
  const { data: r, error, loading, reload } = useLoad(() => resumesApi.get(id), [id]);
  const [dlError, setDlError] = useState(null);

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  return (
    <>
      <PageHeader title={r.candidateName || 'Resume'} subtitle={`${r.fileName ?? ''} · analysed ${dateTime(r.analyzedAt)}`}
        back={{ to: '/resume-analyzer', label: 'Resume Analyzer' }}
        actions={<button className="btn" onClick={() => downloadFile(resumesApi.filePath(id), r.fileName).catch(setDlError)}>Download original</button>} />
      <ErrorBox error={dlError} />
      <Card title="📄 Resume Agent analysis"><ResumeAnalysis resume={r} /></Card>
    </>
  );
}
