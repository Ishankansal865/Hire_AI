# Creates demo accounts and one demo job the first time HireAI runs. Safe to run again.
$B = 'http://localhost:8080'
function Register($email, $name, $role, $company) {
  $body = @{ email = $email; password = 'password123'; fullName = $name; role = $role; company = $company } | ConvertTo-Json
  try { Invoke-RestMethod -Method Post -Uri "$B/api/auth/register" -ContentType 'application/json' -Body $body | Out-Null; return $true }
  catch { return $false }   # already exists
}
$newRecruiter = Register 'recruiter@hireai.dev' 'Demo Recruiter' 'RECRUITER' 'HireAI Demo'
$newCandidate = Register 'candidate@hireai.dev' 'Demo Candidate' 'CANDIDATE' $null
if ($newRecruiter) {
  try {
    $login = @{ email = 'recruiter@hireai.dev'; password = 'password123' } | ConvertTo-Json
    $token = (Invoke-RestMethod -Method Post -Uri "$B/api/auth/login" -ContentType 'application/json' -Body $login).token
    $job = @{
      title = 'Java Backend Developer'; department = 'Engineering'; location = 'Ghaziabad (Hybrid)'
      employmentType = 'FULL_TIME'; experienceMin = 2; experienceMax = 6
      description = 'We are looking for a backend developer to build REST APIs with Java and Spring Boot, design PostgreSQL schemas, and ship services in Docker. You will work with the product team and review code with other engineers.'
      requiredSkills = @('java', 'spring boot', 'postgresql', 'docker', 'rest api'); autoPublish = $true; shortlistThreshold = 60
    } | ConvertTo-Json
    Invoke-RestMethod -Method Post -Uri "$B/api/jobs" -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' -Body $job | Out-Null
    Write-Host '  Demo accounts and a demo job created'
  } catch { Write-Host '  Demo accounts created (demo job could not be created)' }
} else {
  Write-Host '  Demo accounts already exist'
}
