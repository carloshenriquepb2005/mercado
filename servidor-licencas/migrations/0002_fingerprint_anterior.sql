-- Máquina desvinculada pela "liberação de troca de máquina", guardada para permitir reverter a liberação
-- enquanto nenhum computador novo for vinculado. NULL quando não há liberação pendente.
ALTER TABLE instalacoes ADD COLUMN fingerprint_anterior TEXT;
