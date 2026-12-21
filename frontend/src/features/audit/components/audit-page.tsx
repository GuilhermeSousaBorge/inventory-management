"use client";

// Tela de auditoria (só admin): quem fez o quê, em qual registro e quando, do mais
// novo para o mais antigo. Mostra só os campos que mudaram, com o antes e o depois.

import { useState } from "react";
import { useResourceList } from "@/components/resource/hooks";
import { PageHeader } from "@/components/resource/page-header";
import { Pagination } from "@/components/resource/pagination";
import { PeriodFields } from "@/components/resource/period-fields";
import { NativeSelect } from "@/components/ui/native-select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { USERS_KEY, usersApi } from "@/features/users/api";
import { ApiError } from "@/lib/api/errors";
import { formatDateTime } from "@/lib/format";
import { defaultPeriod, type Period } from "@/lib/period";
import {
  type AuditAction,
  type AuditEntity,
  type AuditEntry,
  auditActionLabels,
  auditEntityLabels,
} from "../api";
import { fieldLabel, formatAuditValue } from "../format";
import { useAudit } from "../hooks";

function Changes({ entry }: { entry: AuditEntry }) {
  const fields = Object.entries(entry.changes);
  if (fields.length === 0) {
    return null;
  }
  return (
    <ul className="space-y-0.5 text-sm">
      {fields.map(([field, change]) => (
        <li key={field}>
          <span className="font-medium">{fieldLabel(field)}:</span>{" "}
          <span className="text-muted-foreground line-through">
            {formatAuditValue(field, change.before)}
          </span>{" "}
          → {formatAuditValue(field, change.after)}
        </li>
      ))}
    </ul>
  );
}

export function AuditPage() {
  const users = useResourceList(USERS_KEY, usersApi, { size: 100 });
  const [userId, setUserId] = useState("");
  const [entityType, setEntityType] = useState<AuditEntity | "">("");
  const [action, setAction] = useState<AuditAction | "">("");
  const [period, setPeriod] = useState<Period>(() => defaultPeriod());
  const [page, setPage] = useState(0);
  const audit = useAudit({ userId, entityType, action, ...period, page });

  /** Todo filtro novo volta para a primeira página. */
  function filter<T>(set: (value: T) => void) {
    return (value: T) => {
      set(value);
      setPage(0);
    };
  }

  const rows = audit.data?.content;
  return (
    <section className="space-y-4">
      <PageHeader
        title="Auditoria"
        description="Quem criou, editou, desativou ou entrou no sistema, e o que mudou."
      />
      <div className="flex flex-wrap items-center gap-3">
        <NativeSelect
          aria-label="Filtrar por pessoa"
          className="w-48"
          value={userId}
          onChange={(event) => filter(setUserId)(event.target.value)}
        >
          <option value="">Todas as pessoas</option>
          {users.data?.content.map((user) => (
            <option key={user.id} value={user.id}>
              {user.name}
            </option>
          ))}
        </NativeSelect>
        <NativeSelect
          aria-label="Filtrar por registro"
          className="w-44"
          value={entityType}
          onChange={(event) =>
            filter(setEntityType)(event.target.value as AuditEntity | "")
          }
        >
          <option value="">Todos os registros</option>
          {Object.entries(auditEntityLabels).map(([code, label]) => (
            <option key={code} value={code}>
              {label}
            </option>
          ))}
        </NativeSelect>
        <NativeSelect
          aria-label="Filtrar por ação"
          className="w-48"
          value={action}
          onChange={(event) =>
            filter(setAction)(event.target.value as AuditAction | "")
          }
        >
          <option value="">Todas as ações</option>
          {Object.entries(auditActionLabels).map(([code, label]) => (
            <option key={code} value={code}>
              {label}
            </option>
          ))}
        </NativeSelect>
        <PeriodFields value={period} onChange={filter(setPeriod)} />
      </div>
      {audit.error instanceof ApiError && (
        <p role="alert" className="text-sm text-destructive">
          {audit.error.message}
        </p>
      )}
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Quando</TableHead>
            <TableHead>Quem</TableHead>
            <TableHead>Ação</TableHead>
            <TableHead>Registro</TableHead>
            <TableHead>O que mudou</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {audit.isLoading && (
            <TableRow>
              <TableCell colSpan={5} className="text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {rows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={5} className="text-muted-foreground">
                Nada registrado no período.
              </TableCell>
            </TableRow>
          )}
          {rows?.map((entry) => (
            <TableRow key={entry.id} className="align-top">
              <TableCell className="whitespace-nowrap">
                {formatDateTime(entry.occurredAt)}
              </TableCell>
              <TableCell>{entry.user?.name ?? "—"}</TableCell>
              <TableCell>{auditActionLabels[entry.action]}</TableCell>
              <TableCell>
                <span className="text-muted-foreground">
                  {auditEntityLabels[entry.entityType]}
                </span>{" "}
                {entry.label}
                {entry.unit && (
                  <span className="text-muted-foreground">
                    {" "}
                    · {entry.unit.name}
                  </span>
                )}
              </TableCell>
              <TableCell>
                <Changes entry={entry} />
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {audit.data && (
        <Pagination
          page={audit.data.page}
          totalPages={audit.data.totalPages}
          totalElements={audit.data.totalElements}
          onPage={setPage}
        />
      )}
    </section>
  );
}
