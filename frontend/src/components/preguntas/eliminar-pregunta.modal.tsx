"use client";

import { useState } from "react";
import { Button, Modal, Stack, useToast } from "react-ui-lib";
import { apiRequest, ApiError } from "@/service/api";

type EliminarPreguntaModalProps = {
  open: boolean;
  pregunta: { id: number; nombre: string } | null;
  onClose: () => void;
  onEliminada: () => void;
};

export function EliminarPreguntaModal({
  open,
  pregunta,
  onClose,
  onEliminada,
}: EliminarPreguntaModalProps) {
  const { toast } = useToast();
  const [eliminando, setEliminando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleConfirmar() {
    if (!pregunta) return;
    try {
      setEliminando(true);
      setError(null);

      await apiRequest<void>(`/preguntas/${pregunta.id}`, {
        method: "DELETE",
      });

      toast({ title: "La pregunta fue dada de baja con éxito" });
      onEliminada();
      onClose();
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : "No se pudo dar de baja la pregunta.";
      setError(msg);
    } finally {
      setEliminando(false);
    }
  }

  return (
    <Modal
      open={open}
      onOpenChange={(abierto) => {
        if (!abierto && !eliminando) onClose();
      }}
      title="Confirmar baja de pregunta"
    >
      <Stack gap="md">
        <p className="text-sm">
          ¿Está seguro de que desea dar de baja la pregunta{" "}
          <strong>{pregunta?.nombre}</strong>?
        </p>

        {error && <p className="text-sm text-red-600">{error}</p>}

        <Stack direction="row" gap="sm" justify="end">
          <Button variant="secondary" disabled={eliminando} onClick={onClose}>
            Cancelar
          </Button>
          <Button variant="destructive" disabled={eliminando} onClick={handleConfirmar}>
            {eliminando ? "Eliminando..." : "Eliminar"}
          </Button>
        </Stack>
      </Stack>
    </Modal>
  );
}