"use client";

import { useState } from "react";
import { Button, Modal, Stack, useToast } from "react-ui-lib";
import { ApiError } from "@/service/api";
import { eliminarPregunta } from "@/service/preguntas";

type EliminarPreguntaModalProps = {
  open: boolean;
  pregunta: { id: number; nombre: string } | null;
  onClose: () => void;
  onEliminada: () => void;
};

/** CU 23: confirmación de la baja lógica de una pregunta. */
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

      await eliminarPregunta(pregunta.id);

      toast({ title: "La pregunta ha sido dada de baja exitosamente." });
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
        if (!abierto && !eliminando) {
          setError(null);
          onClose();
        }
      }}
      title="Dar de baja pregunta"
    >
      <Stack gap="md">
        <p className="text-sm">
          ¿Está seguro que desea dar de baja esta pregunta?{" "}
          <strong>{pregunta?.nombre}</strong>
        </p>

        {error && <p className="text-sm text-red-600">{error}</p>}

        <Stack direction="row" gap="sm" justify="end">
          <Button variant="secondary" disabled={eliminando} onClick={onClose}>
            No
          </Button>
          <Button variant="destructive" disabled={eliminando} onClick={handleConfirmar}>
            {eliminando ? "Dando de baja..." : "Sí, dar de baja"}
          </Button>
        </Stack>
      </Stack>
    </Modal>
  );
}
