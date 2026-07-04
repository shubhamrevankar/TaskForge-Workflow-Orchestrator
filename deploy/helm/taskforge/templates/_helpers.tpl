{{- define "taskforge.labels" -}}
app.kubernetes.io/name: taskforge
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}
{{- define "taskforge.securityContext" -}}
runAsNonRoot: true
runAsUser: 10001
seccompProfile: { type: RuntimeDefault }
{{- end }}
{{- define "taskforge.containerSecurityContext" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
capabilities: { drop: ["ALL"] }
{{- end }}
